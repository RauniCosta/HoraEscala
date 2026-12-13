package br.com.pontosync.ui.punch

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Base64
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import br.com.pontosync.domain.model.PunchReceiptSource
import br.com.pontosync.domain.model.PunchReminderConfig
import br.com.pontosync.domain.parser.PunchReceiptParser
import br.com.pontosync.domain.repository.PunchReceiptRepository
import br.com.pontosync.domain.repository.PunchReminderConfigRepository
import br.com.pontosync.domain.repository.PunchReminderController
import br.com.pontosync.ui.components.EditorialHairline
import br.com.pontosync.ui.theme.PontoSyncTheme
import br.com.pontosync.ui.theme.PontoSyncThemeDefaults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.koin.android.ext.android.inject

/**
 * Activity dedicada em tela cheia (acelerada por hardware) para abrir o Rhevolution / PontoWeb
 * exatamente na URL https://pontoweb.sp.senac.br/app/login sem as limitações de WebView em Dialog:
 * - LayoutParams MATCH_PARENT explícitos para SPAs React / Mapbox GL / Leaflet.
 * - Polyfill precoce de window.Notification (evita ReferenceError do Firebase Messaging no WebView).
 * - Suporte nativo a alert/confirm, geolocalização, câmera, cookies e botão Voltar.
 * - Captura automática de comprovantes Portaria 671 (DOM + Download PDF/blob:) salvando direto no Room.
 */
class PontoWebActivity : ComponentActivity() {

    private val receiptRepository: PunchReceiptRepository by inject()
    private val reminderConfigRepository: PunchReminderConfigRepository by inject()
    private val reminderController: PunchReminderController by inject()
    private val receiptParser: PunchReceiptParser by inject()

    private val httpClient by lazy { OkHttpClient() }
    private var webView: WebView? = null
    private var pendingGeoCallback: Pair<String, GeolocationPermissions.Callback>? = null
    private var pendingPermissionRequest: PermissionRequest? = null

    private var pageProgress by mutableIntStateOf(0)
    private var currentUrlDisplay by mutableStateOf(EXACT_PORTAL_URL)
    private var loadErrorMessage by mutableStateOf<String?>(null)
    private var captureBannerMessage by mutableStateOf<String?>(null)

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        pendingGeoCallback?.let { (origin, callback) ->
            callback.invoke(origin, granted, false)
            pendingGeoCallback = null
        }
    }

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val req = pendingPermissionRequest ?: return@registerForActivityResult
        if (granted) {
            req.grant(req.resources)
        } else {
            req.deny()
        }
        pendingPermissionRequest = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val targetUrl = intent.getStringExtra(EXTRA_PORTAL_URL)
            ?.trim()
            ?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
            ?: EXACT_PORTAL_URL
        currentUrlDisplay = targetUrl

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val view = webView
                if (view != null && view.canGoBack()) {
                    view.goBack()
                } else {
                    finish()
                }
            }
        })

        setContent {
            PontoSyncTheme {
                PontoWebActivityContent(
                    currentUrl = currentUrlDisplay,
                    progress = pageProgress,
                    errorMessage = loadErrorMessage,
                    captureBanner = captureBannerMessage,
                    onClose = { finish() },
                    onManualScan = {
                        webView?.evaluateJavascript(MANUAL_SCAN_JS, null)
                    },
                    onReload = {
                        loadErrorMessage = null
                        val view = webView
                        if (view != null) {
                            view.loadUrl(targetUrl)
                        }
                    },
                    onOpenExternalChrome = {
                        openInExternalBrowser(this, targetUrl)
                    },
                    webViewFactory = { ctx -> createConfiguredWebView(ctx, targetUrl) }
                )
            }
        }
    }

    override fun onDestroy() {
        webView?.apply {
            stopLoading()
            removeJavascriptInterface("PontoSyncBridge")
            destroy()
        }
        webView = null
        super.onDestroy()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createConfiguredWebView(ctx: Context, initialUrl: String): WebView {
        return WebView(ctx).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )

            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(this, true)

            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowContentAccess = true
            settings.javaScriptCanOpenWindowsAutomatically = true
            settings.setSupportMultipleWindows(false)
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            settings.setGeolocationEnabled(true)
            settings.mediaPlaybackRequiresUserGesture = false
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            // User-Agent de Chrome Android padrão (remove "; wv" sem quebrar ua-parser-js do Rhevolution)
            settings.userAgentString = settings.userAgentString
                .replace("; wv)", ")")
                .replace("; wv;", ";")
                .replace("Version/4.0 ", "")

            addJavascriptInterface(
                ReceiptJsBridge(
                    onText = { text -> handleCapturedText(text) },
                    onPdfBase64 = { base64 -> handleCapturedBase64Pdf(base64) }
                ),
                "PontoSyncBridge"
            )

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    pageProgress = newProgress
                }

                override fun onJsAlert(
                    view: WebView?,
                    url: String?,
                    message: String?,
                    result: JsResult?
                ): Boolean {
                    if (isFinishing || isDestroyed) {
                        result?.confirm()
                        return true
                    }
                    android.app.AlertDialog.Builder(this@PontoWebActivity)
                        .setTitle("Rhevolution")
                        .setMessage(message.orEmpty())
                        .setPositiveButton("OK") { _, _ -> result?.confirm() }
                        .setOnCancelListener { result?.cancel() }
                        .show()
                    return true
                }

                override fun onJsConfirm(
                    view: WebView?,
                    url: String?,
                    message: String?,
                    result: JsResult?
                ): Boolean {
                    if (isFinishing || isDestroyed) {
                        result?.cancel()
                        return true
                    }
                    android.app.AlertDialog.Builder(this@PontoWebActivity)
                        .setTitle("Rhevolution")
                        .setMessage(message.orEmpty())
                        .setPositiveButton("Confirmar") { _, _ -> result?.confirm() }
                        .setNegativeButton("Cancelar") { _, _ -> result?.cancel() }
                        .setOnCancelListener { result?.cancel() }
                        .show()
                    return true
                }

                override fun onGeolocationPermissionsShowPrompt(
                    origin: String?,
                    callback: GeolocationPermissions.Callback?
                ) {
                    if (origin == null || callback == null) return
                    val isTrusted = Uri.parse(origin).host
                        ?.equals(TRUSTED_HOST, ignoreCase = true) == true
                    if (!isTrusted) {
                        callback.invoke(origin, false, false)
                        return
                    }
                    val hasFine = ContextCompat.checkSelfPermission(
                        this@PontoWebActivity,
                        Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    val hasCoarse = ContextCompat.checkSelfPermission(
                        this@PontoWebActivity,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasFine || hasCoarse) {
                        callback.invoke(origin, true, false)
                    } else {
                        pendingGeoCallback = origin to callback
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                }

                override fun onPermissionRequest(request: PermissionRequest?) {
                    if (request == null) return
                    val isTrusted = request.origin?.host
                        ?.equals(TRUSTED_HOST, ignoreCase = true) == true
                    if (!isTrusted) {
                        request.deny()
                        return
                    }
                    val needsCamera = request.resources.any { it == PermissionRequest.RESOURCE_VIDEO_CAPTURE }
                    if (needsCamera) {
                        val hasCam = ContextCompat.checkSelfPermission(
                            this@PontoWebActivity,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasCam) {
                            request.grant(request.resources)
                        } else {
                            pendingPermissionRequest = request
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    } else {
                        request.grant(request.resources)
                    }
                }

                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                    return true
                }
            }

            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    loadErrorMessage = null
                    if (!url.isNullOrBlank()) {
                        currentUrlDisplay = url
                    }
                    // Polyfill seguro de window.Notification antes de o bundle React/Firebase rodar
                    view?.evaluateJavascript(NOTIFICATION_POLYFILL_JS, null)
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val uri = request?.url ?: return false
                    val scheme = uri.scheme.orEmpty().lowercase()
                    if (scheme != "http" && scheme != "https") {
                        runCatching { startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                        return true
                    }
                    return false
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    CookieManager.getInstance().flush()
                    if (!url.isNullOrBlank()) {
                        currentUrlDisplay = url
                    }
                    val host = url?.let { Uri.parse(it).host }.orEmpty()
                    if (host.equals(TRUSTED_HOST, ignoreCase = true)) {
                        view?.evaluateJavascript(NOTIFICATION_POLYFILL_JS, null)
                        view?.evaluateJavascript(DOM_OBSERVER_JS, null)
                    }
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    if (request?.isForMainFrame == true) {
                        loadErrorMessage = "Não foi possível carregar (${error?.description ?: "sem resposta"}). Tente recarregar ou abrir no Chrome."
                    }
                }

                override fun onReceivedHttpError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    errorResponse: WebResourceResponse?
                ) {
                    if (request?.isForMainFrame == true && (errorResponse?.statusCode ?: 200) >= 400) {
                        loadErrorMessage = "O servidor retornou HTTP ${errorResponse?.statusCode}. Toque em Recarregar ou Abrir no Chrome."
                    }
                }

                override fun onRenderProcessGone(
                    view: WebView?,
                    detail: RenderProcessGoneDetail?
                ): Boolean {
                    loadErrorMessage = "A página foi reiniciada por memória. Toque em Abrir no Chrome para acesso direto."
                    return true
                }
            }

            setDownloadListener { url, userAgent, _, mimeType, _ ->
                when {
                    url.startsWith("blob:") -> {
                        evaluateJavascript(buildBlobFetchJs(url), null)
                    }
                    url.startsWith("data:") && url.contains("base64,") -> {
                        handleCapturedBase64Pdf(url)
                    }
                    url.startsWith("http://") || url.startsWith("https://") -> {
                        lifecycleScope.launch {
                            downloadWithCookies(
                                url = url,
                                userAgent = userAgent,
                                cookie = CookieManager.getInstance().getCookie(url),
                                mimeType = mimeType
                            )
                        }
                    }
                }
            }

            webView = this
            loadUrl(initialUrl)
        }
    }

    private fun handleCapturedText(rawText: String) {
        lifecycleScope.launch {
            receiptParser.parse(rawText, PunchReceiptSource.WEBVIEW_AUTO, System.currentTimeMillis()).fold(
                onSuccess = { parsed ->
                    val added = receiptRepository.saveReceipts(parsed)
                    if (reminderConfigRepository.getConfig().enabled) {
                        reminderController.rescheduleNextReminder()
                    }
                    val latest = parsed.last()
                    captureBannerMessage = if (added > 0) {
                        "Comprovante capturado · ${latest.time} (NSR ${latest.nsr})"
                    } else {
                        "Comprovante NSR ${latest.nsr} (${latest.time}) já salvo"
                    }
                },
                onFailure = {
                    // Ignora textos da tela que não sejam comprovantes; só avisa em captura manual
                }
            )
        }
    }

    private fun handleCapturedBase64Pdf(base64OrDataUrl: String) {
        lifecycleScope.launch {
            val clean = base64OrDataUrl.substringAfter("base64,", base64OrDataUrl)
            val bytes = runCatching { Base64.decode(clean, Base64.DEFAULT) }.getOrNull() ?: return@launch
            if (bytes.isEmpty()) return@launch
            handleCapturedPdfBytes(bytes)
        }
    }

    private suspend fun handleCapturedPdfBytes(bytes: ByteArray) {
        receiptRepository.extractAndParsePdfBytes(bytes, PunchReceiptSource.WEBVIEW_DOWNLOAD).fold(
            onSuccess = { parsed ->
                val added = receiptRepository.saveReceipts(parsed)
                if (reminderConfigRepository.getConfig().enabled) {
                    reminderController.rescheduleNextReminder()
                }
                val latest = parsed.last()
                captureBannerMessage = if (added > 0) {
                    "PDF coletado · ${latest.time} (NSR ${latest.nsr})"
                } else {
                    "Comprovante NSR ${latest.nsr} já salvo"
                }
            },
            onFailure = { err ->
                captureBannerMessage = "PDF baixado, mas sem NSR reconhecido (${err.message})."
            }
        )
    }

    private suspend fun downloadWithCookies(
        url: String,
        userAgent: String?,
        cookie: String?,
        mimeType: String?
    ) {
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val reqBuilder = Request.Builder().url(url)
                if (!cookie.isNullOrBlank()) reqBuilder.header("Cookie", cookie)
                if (!userAgent.isNullOrBlank()) reqBuilder.header("User-Agent", userAgent)
                httpClient.newCall(reqBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val contentType = response.header("Content-Type") ?: mimeType.orEmpty()
                    val bytes = response.body?.bytes() ?: return@use null
                    contentType to bytes
                }
            }.getOrNull()
        } ?: return

        val (contentType, bytes) = result
        val isPdf = contentType.contains("pdf", ignoreCase = true) ||
            (bytes.size >= 4 && bytes[0] == '%'.code.toByte() && bytes[1] == 'P'.code.toByte() &&
                bytes[2] == 'D'.code.toByte() && bytes[3] == 'F'.code.toByte())
        if (isPdf) {
            handleCapturedPdfBytes(bytes)
        } else {
            handleCapturedText(bytes.decodeToString())
        }
    }

    private class ReceiptJsBridge(
        private val onText: (String) -> Unit,
        private val onPdfBase64: (String) -> Unit
    ) {
        @JavascriptInterface
        fun onPageTextCaptured(text: String) {
            if (text.isNotBlank()) onText(text)
        }

        @JavascriptInterface
        fun onPdfBase64Captured(base64DataUrl: String) {
            if (base64DataUrl.isNotBlank()) onPdfBase64(base64DataUrl)
        }
    }

    companion object {
        const val EXACT_PORTAL_URL = PunchReminderConfig.DEFAULT_PORTAL_URL
        private const val TRUSTED_HOST = "pontoweb.sp.senac.br"
        private const val EXTRA_PORTAL_URL = "extra_portal_url"

        fun createIntent(context: Context, url: String = EXACT_PORTAL_URL): Intent {
            return Intent(context, PontoWebActivity::class.java).apply {
                putExtra(EXTRA_PORTAL_URL, url.trim().ifBlank { EXACT_PORTAL_URL })
            }
        }

        fun openInExternalBrowser(context: Context, url: String = EXACT_PORTAL_URL) {
            val safeUrl = url.trim().ifBlank { EXACT_PORTAL_URL }
            val uri = Uri.parse(safeUrl)
            // Tenta Chrome primeiro, depois qualquer navegador padrão
            val chromeIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                setPackage("com.android.chrome")
            }
            val genericIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
            }
            val launched = runCatching { context.startActivity(chromeIntent) }.isSuccess ||
                runCatching { context.startActivity(genericIntent) }.isSuccess
            if (!launched) {
                Toast.makeText(context, "Nenhum navegador encontrado para abrir $safeUrl", Toast.LENGTH_LONG).show()
            }
        }

        private val NOTIFICATION_POLYFILL_JS = """
            (function() {
                try {
                    if (typeof window.Notification === 'undefined') {
                        window.Notification = function() {};
                        window.Notification.permission = 'denied';
                        window.Notification.requestPermission = function(cb) {
                            if (typeof cb === 'function') cb('denied');
                            return Promise.resolve('denied');
                        };
                    }
                } catch (e) {}
            })();
        """.trimIndent()

        private val MANUAL_SCAN_JS = """
            (function() {
                try {
                    var text = (document.body && document.body.innerText) ? document.body.innerText : '';
                    if (window.PontoSyncBridge && text.length > 0) {
                        window.PontoSyncBridge.onPageTextCaptured(text);
                    }
                } catch (e) {}
            })();
        """.trimIndent()

        private val DOM_OBSERVER_JS = """
            (function() {
                if (window.__pontosyncObserved) return;
                window.__pontosyncObserved = true;
                var lastSent = '';
                var timer = null;

                function scan() {
                    try {
                        var text = (document.body && document.body.innerText) ? document.body.innerText : '';
                        if (/NSR:\s*\d+/i.test(text) && /\d{2}\/\d{2}\/\d{4}\s+\d{2}:\d{2}/.test(text)) {
                            if (text !== lastSent && window.PontoSyncBridge) {
                                lastSent = text;
                                window.PontoSyncBridge.onPageTextCaptured(text);
                            }
                        }
                    } catch (e) {}
                }

                function schedule() {
                    if (timer) clearTimeout(timer);
                    timer = setTimeout(scan, 700);
                }

                if (document.body && typeof MutationObserver !== 'undefined') {
                    new MutationObserver(schedule).observe(document.body, {
                        childList: true,
                        subtree: true,
                        characterData: true
                    });
                }
                scan();
            })();
        """.trimIndent()

        private fun buildBlobFetchJs(blobUrl: String): String {
            val escaped = blobUrl.replace("\\", "\\\\").replace("'", "\\'")
            return """
                (function() {
                    try {
                        fetch('$escaped').then(function(r) { return r.blob(); }).then(function(blob) {
                            var reader = new FileReader();
                            reader.onloadend = function() {
                                if (reader.result && window.PontoSyncBridge) {
                                    window.PontoSyncBridge.onPdfBase64Captured(reader.result.toString());
                                }
                            };
                            reader.readAsDataURL(blob);
                        });
                    } catch (e) {}
                })();
            """.trimIndent()
        }
    }
}

@Composable
private fun PontoWebActivityContent(
    currentUrl: String,
    progress: Int,
    errorMessage: String?,
    captureBanner: String?,
    onClose: () -> Unit,
    onManualScan: () -> Unit,
    onReload: () -> Unit,
    onOpenExternalChrome: () -> Unit,
    webViewFactory: (Context) -> WebView
) {
    val palette = PontoSyncThemeDefaults.palette
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = palette.canvas
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Fechar Rhevolution",
                        tint = palette.inkPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Rhevolution · PontoWeb",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = currentUrl,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(onClick = onManualScan) {
                    Icon(
                        imageVector = Icons.Outlined.DocumentScanner,
                        contentDescription = null,
                        tint = palette.credit,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "Capturar",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.credit,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
                IconButton(onClick = onReload) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Recarregar",
                        tint = palette.inkSecondary
                    )
                }
                IconButton(onClick = onOpenExternalChrome) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInBrowser,
                        contentDescription = "Abrir no Chrome",
                        tint = palette.inkSecondary
                    )
                }
            }

            if (progress in 1..99) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth(),
                    color = palette.credit,
                    trackColor = palette.surfaceSubtle
                )
            }

            if (!errorMessage.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.debitWash)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = palette.debit,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.debit,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(onClick = onOpenExternalChrome) {
                        Text("Chrome", style = MaterialTheme.typography.labelMedium, color = palette.debit)
                    }
                }
            }

            if (!captureBanner.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.creditWash)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = palette.credit,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = captureBanner,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = palette.credit,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            EditorialHairline()

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = webViewFactory
                )
            }
        }
    }
}
