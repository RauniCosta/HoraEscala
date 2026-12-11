package br.com.pontosync

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.pontosync.data.reminder.PunchReminderNotificationHelper
import br.com.pontosync.di.appModule
import br.com.pontosync.domain.model.DeveloperProfile
import br.com.pontosync.domain.model.PunchReceiptSource
import br.com.pontosync.domain.model.UserEmailProfile
import br.com.pontosync.domain.repository.UserProfileRepository
import br.com.pontosync.ui.components.EditorialHairline
import br.com.pontosync.ui.components.ImpeccableMotion
import br.com.pontosync.ui.dashboard.DashboardScreen
import br.com.pontosync.ui.dashboard.DashboardViewModel
import br.com.pontosync.ui.importer.ImportScreen
import br.com.pontosync.ui.importer.ImportViewModel
import br.com.pontosync.ui.justification.JustificationScreen
import br.com.pontosync.ui.justification.JustificationViewModel
import br.com.pontosync.ui.punch.PunchTrackerScreen
import br.com.pontosync.ui.punch.PunchTrackerViewModel
import br.com.pontosync.ui.schedule.ScheduleCompensationScreen
import br.com.pontosync.ui.schedule.ScheduleCompensationViewModel
import br.com.pontosync.ui.theme.PontoSyncTheme
import br.com.pontosync.ui.theme.PontoSyncThemeDefaults
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import org.koin.core.context.startKoin

class PontoSyncApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@PontoSyncApplication)
            modules(appModule)
        }
    }
}

data class PendingAppLaunchAction(
    val openPontoTab: Boolean = false,
    val openPontoWeb: Boolean = false,
    val sharedReceiptPdfUri: Uri? = null,
    val sharedReceiptText: String? = null,
    val eventId: Long = System.nanoTime()
)

class MainActivity : ComponentActivity() {

    private val pendingLaunchAction = MutableStateFlow<PendingAppLaunchAction?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        PunchReminderNotificationHelper.ensureChannel(applicationContext)
        handleIncomingIntent(intent)
        setContent {
            PontoSyncTheme {
                val launchAction by pendingLaunchAction.collectAsStateWithLifecycle()
                PontoSyncAppRoot(
                    pendingLaunchAction = launchAction,
                    onConsumeLaunchAction = { pendingLaunchAction.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val openTab = intent.getBooleanExtra(PunchReminderNotificationHelper.EXTRA_OPEN_PONTO_TAB, false)
        val openWeb = intent.getBooleanExtra(PunchReminderNotificationHelper.EXTRA_OPEN_PONTO_WEB, false)
        if (openTab || openWeb) {
            pendingLaunchAction.value = PendingAppLaunchAction(
                openPontoTab = true,
                openPontoWeb = openWeb
            )
            return
        }

        if (intent.action == Intent.ACTION_SEND) {
            val type = intent.type.orEmpty()
            if (type.contains("pdf", ignoreCase = true)) {
                @Suppress("DEPRECATION")
                val uri = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                if (uri != null) {
                    pendingLaunchAction.value = PendingAppLaunchAction(
                        openPontoTab = true,
                        sharedReceiptPdfUri = uri
                    )
                }
            } else if (type.startsWith("text/", ignoreCase = true)) {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (!text.isNullOrBlank()) {
                    pendingLaunchAction.value = PendingAppLaunchAction(
                        openPontoTab = true,
                        sharedReceiptText = text
                    )
                }
            }
        }
    }
}

private data class NavTabItem(
    val index: Int,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val NAV_TABS = listOf(
    NavTabItem(0, "Saldo", Icons.Filled.Schedule, Icons.Outlined.Schedule),
    NavTabItem(1, "Ponto", Icons.Filled.Fingerprint, Icons.Outlined.Fingerprint),
    NavTabItem(2, "Importar", Icons.Filled.Description, Icons.Outlined.Description),
    NavTabItem(3, "Agenda", Icons.Filled.CalendarToday, Icons.Outlined.CalendarToday),
    NavTabItem(4, "Justificar", Icons.Filled.EditNote, Icons.Outlined.EditNote)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PontoSyncAppRoot(
    pendingLaunchAction: PendingAppLaunchAction? = null,
    onConsumeLaunchAction: () -> Unit = {}
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var openPontoWebOnTab by rememberSaveable { mutableStateOf(false) }
    var showDeveloperDialog by rememberSaveable { mutableStateOf(false) }
    var showProfileDialog by rememberSaveable { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val palette = PontoSyncThemeDefaults.palette
    val scope = rememberCoroutineScope()

    val profileRepository: UserProfileRepository = koinInject()
    val savedProfile by profileRepository.observeProfile().collectAsStateWithLifecycle(initialValue = UserEmailProfile())

    val dashboardViewModel: DashboardViewModel = koinViewModel()
    val punchTrackerViewModel: PunchTrackerViewModel = koinViewModel()
    val importViewModel: ImportViewModel = koinViewModel()
    val scheduleViewModel: ScheduleCompensationViewModel = koinViewModel()
    val justificationViewModel: JustificationViewModel = koinViewModel()

    val dashboardState by dashboardViewModel.uiState.collectAsStateWithLifecycle()
    val punchState by punchTrackerViewModel.uiState.collectAsStateWithLifecycle()
    val importState by importViewModel.uiState.collectAsStateWithLifecycle()
    val scheduleState by scheduleViewModel.uiState.collectAsStateWithLifecycle()
    val justificationState by justificationViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(pendingLaunchAction?.eventId) {
        val action = pendingLaunchAction ?: return@LaunchedEffect
        if (action.openPontoTab) {
            selectedTab = 1
        }
        if (action.openPontoWeb) {
            openPontoWebOnTab = true
        }
        action.sharedReceiptPdfUri?.let { uri ->
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()?.let { bytes ->
                punchTrackerViewModel.importReceiptPdfBytes(bytes, PunchReceiptSource.SHARE_INTENT)
            }
        }
        action.sharedReceiptText?.let { sharedText ->
            punchTrackerViewModel.captureReceiptText(sharedText, PunchReceiptSource.SHARE_INTENT)
        }
        onConsumeLaunchAction()
    }

    if (showDeveloperDialog) {
        DeveloperInfoDialog(onDismiss = { showDeveloperDialog = false })
    }
    if (showProfileDialog) {
        UserProfileDialog(
            initialProfile = savedProfile,
            onDismiss = { showProfileDialog = false },
            onSave = { updated ->
                scope.launch { profileRepository.saveProfile(updated) }
                showProfileDialog = false
            }
        )
    }

    Scaffold(
        containerColor = palette.canvas,
        topBar = {
            EditorialTopBar(
                onOpenProfile = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showProfileDialog = true
                },
                onOpenAbout = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showDeveloperDialog = true
                }
            )
        },
        bottomBar = {
            EditorialBottomBar(
                selectedTab = selectedTab,
                onSelectTab = { index ->
                    if (index != selectedTab) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedTab = index
                    }
                }
            )
        }
    ) { innerPadding ->
        Crossfade(
            targetState = selectedTab,
            animationSpec = tween(durationMillis = ImpeccableMotion.FAST_MS),
            label = "tab_crossfade"
        ) { tab ->
            when (tab) {
                0 -> DashboardScreen(
                    uiState = dashboardState,
                    onToggleMonth = dashboardViewModel::toggleExpandMonth,
                    onDeleteMonth = dashboardViewModel::deleteTimeCard,
                    onDeleteCompensation = dashboardViewModel::deleteCompensation,
                    onNavigateToSchedule = { selectedTab = 3 },
                    onNavigateToImport = { selectedTab = 2 },
                    modifier = Modifier.padding(innerPadding)
                )
                1 -> PunchTrackerScreen(
                    uiState = punchState,
                    openPortalInitially = openPontoWebOnTab,
                    onConsumedInitialPortalOpen = { openPontoWebOnTab = false },
                    onImportReceiptPdfBytes = punchTrackerViewModel::importReceiptPdfBytes,
                    onCaptureReceiptText = punchTrackerViewModel::captureReceiptText,
                    onDeleteReceipt = punchTrackerViewModel::deleteReceipt,
                    onSetRemindersEnabled = punchTrackerViewModel::setRemindersEnabled,
                    onSetScaleCode = punchTrackerViewModel::setScaleCode,
                    onSetLeadMinutes = punchTrackerViewModel::setLeadMinutes,
                    onSetSkipHolidays = punchTrackerViewModel::setSkipHolidays,
                    onSetSkipCompensations = punchTrackerViewModel::setSkipCompensations,
                    onSendTestNotification = punchTrackerViewModel::sendTestNotification,
                    onToggleExpandDay = punchTrackerViewModel::toggleExpandDay,
                    onClearPortalBanner = punchTrackerViewModel::clearPortalBanner,
                    modifier = Modifier.padding(innerPadding)
                )
                2 -> ImportScreen(
                    uiState = importState,
                    onImportPdfBytes = importViewModel::importPdfBytes,
                    onImportAllSamples = importViewModel::importAllFiveSamples,
                    onToggleInspectMonth = importViewModel::toggleInspectMonth,
                    onDeleteMonth = importViewModel::deleteTimeCard,
                    modifier = Modifier.padding(innerPadding)
                )
                3 -> ScheduleCompensationScreen(
                    uiState = scheduleState,
                    onChangeMonth = scheduleViewModel::changeCalendarMonth,
                    onToggleDate = scheduleViewModel::toggleCalendarDate,
                    onSelectShiftPeriod = scheduleViewModel::selectShiftPeriod,
                    onUpdateEmployeeName = scheduleViewModel::updateEmployeeName,
                    onUpdateEmployeeRole = scheduleViewModel::updateEmployeeRole,
                    onUpdateCoordinatorEmail = scheduleViewModel::updateCoordinatorEmail,
                    onUpdateRecipientGreeting = scheduleViewModel::updateRecipientGreeting,
                    onUpdateAdditionalNote = scheduleViewModel::updateAdditionalNote,
                    onSubmitSchedule = scheduleViewModel::submitCompensationRequest,
                    modifier = Modifier.padding(innerPadding)
                )
                else -> JustificationScreen(
                    uiState = justificationState,
                    onImportPdfBytes = justificationViewModel::importJustificationPdf,
                    onSelectFortnight = justificationViewModel::selectFortnight,
                    onChangeFirstFortnightCutoff = justificationViewModel::changeFirstFortnightCutoff,
                    onSaveFirstFortnightCutoff = justificationViewModel::saveCurrentFirstFortnightCutoff,
                    onClearFirstFortnightCutoff = justificationViewModel::clearFirstFortnightCutoff,
                    onChangeFillDate = justificationViewModel::changeFillDate,
                    onToggleExpandRow = justificationViewModel::toggleExpandRow,
                    onUpdateReason = justificationViewModel::updateRowReason,
                    onUpdateBalanceReason = justificationViewModel::updateRowBalanceReason,
                    onUpdateMissingPunch = justificationViewModel::updateMissingPunch,
                    onToggleMissingPunchSlot = justificationViewModel::toggleMissingPunchSlot,
                    onUpdateSenderName = justificationViewModel::updateSenderName,
                    onUpdateRecipientEmail = justificationViewModel::updateRecipientEmail,
                    onExportPdf = justificationViewModel::exportFilledPdf,
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorialTopBar(
    onOpenProfile: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = palette.canvas,
            scrolledContainerColor = palette.canvas,
            titleContentColor = palette.inkPrimary,
            actionIconContentColor = palette.inkSecondary
        ),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(palette.credit, CircleShape)
                )
                Text(
                    text = "PontoSync",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.inkPrimary
                )
            }
        },
        actions = {
            IconButton(onClick = onOpenProfile) {
                Icon(
                    imageVector = Icons.Outlined.PersonOutline,
                    contentDescription = "Meu perfil de e-mail",
                    tint = palette.inkSecondary
                )
            }
            IconButton(onClick = onOpenAbout) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = "Sobre o aplicativo",
                    tint = palette.inkSecondary
                )
            }
        }
    )
}

@Composable
private fun EditorialBottomBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    Surface(
        color = palette.surface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            EditorialHairline()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NAV_TABS.forEach { tab ->
                    val isSelected = selectedTab == tab.index
                    val interactionSource = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Tab
                            ) { onSelectTab(tab.index) }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .height(2.5.dp)
                                .background(
                                    color = if (isSelected) palette.inkPrimary else palette.surface,
                                    shape = RoundedCornerShape(2.dp)
                                )
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        Icon(
                            imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            tint = if (isSelected) palette.inkPrimary else palette.inkMuted,
                            modifier = Modifier.size(21.dp)
                        )
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) palette.inkPrimary else palette.inkMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UserProfileDialog(
    initialProfile: UserEmailProfile,
    onDismiss: () -> Unit,
    onSave: (UserEmailProfile) -> Unit
) {
    val palette = PontoSyncThemeDefaults.palette
    var name by remember(initialProfile) { mutableStateOf(initialProfile.employeeName) }
    var role by remember(initialProfile) { mutableStateOf(initialProfile.employeeRole) }
    var coordinatorEmail by remember(initialProfile) { mutableStateOf(initialProfile.coordinatorEmail) }
    var hrEmail by remember(initialProfile) { mutableStateOf(initialProfile.hrEmail) }
    var greeting by remember(initialProfile) { mutableStateOf(initialProfile.recipientGreeting) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = palette.surface,
        unfocusedContainerColor = palette.surface,
        focusedBorderColor = palette.actionPrimary,
        unfocusedBorderColor = palette.hairline
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        shape = RoundedCornerShape(16.dp),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Perfil para e-mails",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.inkPrimary
                )
                Text(
                    text = "Usado como padrão nos envios de compensação e justificativa.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Seu nome") },
                    placeholder = { Text("Nome completo") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it },
                    label = { Text("Cargo / Setor (opcional)") },
                    placeholder = { Text("Ex.: Analista, Professor...") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = coordinatorEmail,
                    onValueChange = { coordinatorEmail = it },
                    label = { Text("E-mail da Coordenação") },
                    placeholder = { Text("coordenacao@empresa.com") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    shape = RoundedCornerShape(10.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = hrEmail,
                    onValueChange = { hrEmail = it },
                    label = { Text("E-mail do RH (opcional)") },
                    placeholder = { Text("rh@empresa.com") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    shape = RoundedCornerShape(10.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = greeting,
                    onValueChange = { greeting = it },
                    label = { Text("Saudação padrão") },
                    placeholder = { Text("Coordenação") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = palette.inkSecondary)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        UserEmailProfile(
                            employeeName = name,
                            employeeRole = role,
                            coordinatorEmail = coordinatorEmail,
                            recipientGreeting = greeting,
                            hrEmail = hrEmail
                        )
                    )
                }
            ) {
                Text("Salvar", color = palette.inkPrimary, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun DeveloperInfoDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val palette = PontoSyncThemeDefaults.palette
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        shape = RoundedCornerShape(16.dp),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = DeveloperProfile.APP_NAME,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.inkPrimary
                )
                Text(
                    text = "Versão ${DeveloperProfile.VERSION_NAME}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkMuted
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = DeveloperProfile.DEVELOPER_ROLE,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
                EditorialHairline()
                Text(
                    text = "${DeveloperProfile.DEVELOPER_NAME} · ${DeveloperProfile.DEVELOPER_LOCATION}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = palette.inkPrimary
                )
                Text(
                    text = DeveloperProfile.PRIVACY_SUMMARY,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${DeveloperProfile.DEVELOPER_EMAIL}"))
                            runCatching { context.startActivity(intent) }
                        },
                        border = BorderStroke(1.dp, palette.hairline),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Contato", color = palette.inkPrimary)
                    }
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(DeveloperProfile.DEVELOPER_GITHUB))
                            runCatching { context.startActivity(intent) }
                        },
                        border = BorderStroke(1.dp, palette.hairline),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("GitHub", color = palette.inkPrimary)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar", color = palette.inkPrimary, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}
