package br.com.pontosync.ui.punch

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Message
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import br.com.pontosync.ui.components.EditorialHairline
import br.com.pontosync.ui.theme.PontoSyncThemeDefaults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

private const val TRUSTED_PONTOWEB_HOST = "pontoweb.sp.senac.br"

/**
 * Portal integrado do PontoWeb Senac com correção de carregamento para SPAs/SSO corporativos:
 * - User-Agent Chrome Android sem marcador "; wv)" (evita bloqueio/travamento em SSO/WAF).
 * - Suporte a janelas secundárias/popups (onCreateWindow) e MIXED_CONTENT_COMPATIBILITY_MODE.
 * - Observação automática do DOM (NSR + data/hora), interceptação de PDFs/blob: e fallback 1-toque para o Chrome.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PontoWebPortalDialog(
    portalUrl: String,
    captureBannerMessage: String?,
    onCaptureReceiptText: (String) -> Unit,
    onCaptureReceiptPdfBytes: (ByteArray) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = PontoSyncThemeDefaults.palette
    val scope = rememberCoroutineScope()
    val httpClient = remember { OkHttpClient() }

    var pageProgress by remember { mutableIntStateOf(0) }
    var currentHost by remember { mutableStateOf(TRUSTED_PONTOWEB_HOST) }
    var loadErrorMessage by remember { mutableStateOf<String?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var pendingGeoCallback by remember { mutableStateOf<Pair<String, GeolocationPermissions.Callback>?>(null) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val pending = pendingGeoCallback
        if (pending != null) {
            pending.second.invoke(pending.first, granted, false)
            pendingGeoCallback = null
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = palette.canvas
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.surface)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Fechar PontoWeb",
                            tint = palette.inkPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PontoWeb",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = currentHost,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(
                        onClick = { webViewRef?.evaluateJavascript(MANUAL_SCAN_JS, null) }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DocumentScanner,
                            contentDescription = null,
                            tint = palette.credit,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Capturar",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.credit,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            loadErrorMessage = null
                            webViewRef?.reload()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Recarregar página",
                            tint = palette.inkSecondary
                        )
                    }
                    IconButton(
                        onClick = {
                            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(portalUrl))
                            runCatching { context.startActivity(browserIntent) }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.OpenInBrowser,
                            contentDescription = "Abrir no Chrome",
                            tint = palette.inkSecondary
                        )
                    }
                }

                if (pageProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { pageProgress / 100f },
                        modifier = Modifier.fillMaxWidth(),
                        color = palette.credit,
                        trackColor = palette.surfaceSubtle
                    )
                }

                if (!loadErrorMessage.isNullOrBlank()) {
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
                                text = loadErrorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.debit,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = {
                                val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(portalUrl))
                                runCatching { context.startActivity(browserIntent) }
                            }
                        ) {
                            Text("Abrir no Chrome", style = MaterialTheme.typography.labelMedium, color = palette.debit)
                        }
                    }
                }

                if (!captureBannerMessage.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.creditWash)
                            .padding(horizontal = 16.dp, vertical = 9.dp),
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
                            text = captureBannerMessage,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = palette.credit,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                EditorialHairline()

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                val cookieManager = CookieManager.getInstance()
                                cookieManager.setAcceptCookie(true)
                                cookieManager.setAcceptThirdPartyCookies(this, true)

                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.javaScriptCanOpenWindowsAutomatically = true
                                settings.setSupportMultipleWindows(true)
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                settings.cacheMode = WebSettings.LOAD_DEFAULT
                                settings.setGeolocationEnabled(true)
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                settings.builtInZoomControls = true
                                settings.displayZoomControls = false
                                // Remove "; wv)" para evitar travamentos em SPAs/SSO corporativos
                                settings.userAgentString = settings.userAgentString
                                    .replace("; wv", "")
                                    .replace("Version/4.0 ", "")

                                val bridge = PontoWebReceiptJsBridge(
                                    onTextCaptured = { text ->
                                        scope.launch { onCaptureReceiptText(text) }
                                    },
                                    onPdfBase64Captured = { dataUrlOrBase64 ->
                                        scope.launch {
                                            val cleanBase64 = dataUrlOrBase64.substringAfter("base64,", dataUrlOrBase64)
                                            val bytes = runCatching {
                                                Base64.decode(cleanBase64, Base64.DEFAULT)
                                            }.getOrNull()
                                            if (bytes != null && bytes.isNotEmpty()) {
                                                onCaptureReceiptPdfBytes(bytes)
                                            }
                                        }
                                    }
                                )
                                addJavascriptInterface(bridge, "PontoSyncBridge")

                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        pageProgress = newProgress
                                    }

                                    override fun onCreateWindow(
                                        view: WebView?,
                                        isDialog: Boolean,
                                        isUserGesture: Boolean,
                                        resultMsg: Message?
                                    ): Boolean {
                                        val parentView = view ?: return false
                                        val tempWebView = WebView(ctx).apply {
                                            webViewClient = object : WebViewClient() {
                                                override fun shouldOverrideUrlLoading(
                                                    v: WebView?,
                                                    request: WebResourceRequest?
                                                ): Boolean {
                                                    val targetUrl = request?.url?.toString()
                                                    if (!targetUrl.isNullOrBlank()) {
                                                        parentView.loadUrl(targetUrl)
                                                    }
                                                    return true
                                                }
                                            }
                                        }
                                        val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                        transport.webView = tempWebView
                                        resultMsg.sendToTarget()
                                        return true
                                    }

                                    override fun onGeolocationPermissionsShowPrompt(
                                        origin: String?,
                                        callback: GeolocationPermissions.Callback?
                                    ) {
                                        if (origin == null || callback == null) return
                                        val isTrusted = Uri.parse(origin).host
                                            ?.equals(TRUSTED_PONTOWEB_HOST, ignoreCase = true) == true
                                        if (!isTrusted) {
                                            callback.invoke(origin, false, false)
                                            return
                                        }
                                        val hasFine = ContextCompat.checkSelfPermission(
                                            ctx,
                                            Manifest.permission.ACCESS_FINE_LOCATION
                                        ) == PackageManager.PERMISSION_GRANTED
                                        val hasCoarse = ContextCompat.checkSelfPermission(
                                            ctx,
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
                                }

                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val uri = request?.url ?: return false
                                        val scheme = uri.scheme.orEmpty().lowercase()
                                        if (scheme != "http" && scheme != "https") {
                                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                            return true
                                        }
                                        return false
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        loadErrorMessage = null
                                        val host = url?.let { Uri.parse(it).host }.orEmpty()
                                        if (host.isNotBlank()) currentHost = host
                                        if (host.equals(TRUSTED_PONTOWEB_HOST, ignoreCase = true)) {
                                            view?.evaluateJavascript(AUTO_CAPTURE_OBSERVER_JS, null)
                                        }
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?
                                    ) {
                                        if (request?.isForMainFrame == true) {
                                            loadErrorMessage = "Falha ao carregar (${error?.description ?: "conexão"}). Tente recarregar ou abrir no Chrome."
                                        }
                                    }
                                }

                                setDownloadListener { url, userAgent, _, mimeType, _ ->
                                    when {
                                        url.startsWith("blob:") -> {
                                            evaluateJavascript(buildBlobFetchJs(url), null)
                                        }
                                        url.startsWith("data:") && url.contains("base64,") -> {
                                            val b64 = url.substringAfter("base64,")
                                            runCatching { Base64.decode(b64, Base64.DEFAULT) }
                                                .getOrNull()
                                                ?.let { bytes -> onCaptureReceiptPdfBytes(bytes) }
                                        }
                                        url.startsWith("http://") || url.startsWith("https://") -> {
                                            scope.launch {
                                                downloadReceiptWithCookies(
                                                    client = httpClient,
                                                    url = url,
                                                    userAgent = userAgent,
                                                    cookie = CookieManager.getInstance().getCookie(url),
                                                    mimeType = mimeType,
                                                    onPdfBytes = onCaptureReceiptPdfBytes,
                                                    onText = onCaptureReceiptText
                                                )
                                            }
                                        }
                                    }
                                }

                                loadUrl(portalUrl)
                                webViewRef = this
                            }
                        }
                    )
                }
            }
        }
    }
}

private class PontoWebReceiptJsBridge(
    private val onTextCaptured: (String) -> Unit,
    private val onPdfBase64Captured: (String) -> Unit
) {
    @JavascriptInterface
    fun onPageTextCaptured(text: String) {
        if (text.isNotBlank()) onTextCaptured(text)
    }

    @JavascriptInterface
    fun onPdfBase64Captured(base64DataUrl: String) {
        if (base64DataUrl.isNotBlank()) onPdfBase64Captured(base64DataUrl)
    }
}

private suspend fun downloadReceiptWithCookies(
    client: OkHttpClient,
    url: String,
    userAgent: String?,
    cookie: String?,
    mimeType: String?,
    onPdfBytes: (ByteArray) -> Unit,
    onText: (String) -> Unit
) {
    val result = withContext(Dispatchers.IO) {
        runCatching {
            val reqBuilder = Request.Builder().url(url)
            if (!cookie.isNullOrBlank()) reqBuilder.header("Cookie", cookie)
            if (!userAgent.isNullOrBlank()) reqBuilder.header("User-Agent", userAgent)
            client.newCall(reqBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val contentType = response.header("Content-Type") ?: mimeType.orEmpty()
                val bytes = response.body?.bytes() ?: return@use null
                contentType to bytes
            }
        }.getOrNull()
    } ?: return

    val (contentType, bytes) = result
    val looksLikePdf = contentType.contains("pdf", ignoreCase = true) ||
        (bytes.size >= 4 && bytes[0] == '%'.code.toByte() && bytes[1] == 'P'.code.toByte() &&
            bytes[2] == 'D'.code.toByte() && bytes[3] == 'F'.code.toByte())
    if (looksLikePdf) {
        onPdfBytes(bytes)
    } else {
        onText(bytes.decodeToString())
    }
}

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

private val AUTO_CAPTURE_OBSERVER_JS = """
    (function() {
        if (window.__pontosyncHooked) return;
        window.__pontosyncHooked = true;
        var lastSent = '';
        var timer = null;

        function scanDom() {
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

        function scheduleScan() {
            if (timer) clearTimeout(timer);
            timer = setTimeout(scanDom, 600);
        }

        if (document.body && typeof MutationObserver !== 'undefined') {
            var obs = new MutationObserver(scheduleScan);
            obs.observe(document.body, { childList: true, subtree: true, characterData: true });
        }

        if (window.URL && URL.createObjectURL && !URL.__pontosyncWrapped) {
            URL.__pontosyncWrapped = true;
            var origCreate = URL.createObjectURL.bind(URL);
            URL.createObjectURL = function(obj) {
                try {
                    if (obj && obj.type && obj.type.toLowerCase().indexOf('pdf') >= 0 && window.PontoSyncBridge) {
                        var reader = new FileReader();
                        reader.onloadend = function() {
                            if (reader.result) {
                                window.PontoSyncBridge.onPdfBase64Captured(reader.result.toString());
                            }
                        };
                        reader.readAsDataURL(obj);
                    }
                } catch (e) {}
                return origCreate(obj);
            };
        }

        scanDom();
    })();
""".trimIndent()
