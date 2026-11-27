package br.com.pontosync

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.pontosync.di.appModule
import br.com.pontosync.domain.model.DeveloperProfile
import br.com.pontosync.ui.dashboard.DashboardScreen
import br.com.pontosync.ui.dashboard.DashboardViewModel
import br.com.pontosync.ui.importer.ImportScreen
import br.com.pontosync.ui.importer.ImportViewModel
import br.com.pontosync.ui.schedule.ScheduleCompensationScreen
import br.com.pontosync.ui.schedule.ScheduleCompensationViewModel
import br.com.pontosync.ui.theme.PontoSyncTheme
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.compose.koinViewModel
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PontoSyncTheme {
                PontoSyncAppRoot()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PontoSyncAppRoot() {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showDeveloperDialog by rememberSaveable { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val dashboardViewModel: DashboardViewModel = koinViewModel()
    val importViewModel: ImportViewModel = koinViewModel()
    val scheduleViewModel: ScheduleCompensationViewModel = koinViewModel()

    val dashboardState by dashboardViewModel.uiState.collectAsStateWithLifecycle()
    val importState by importViewModel.uiState.collectAsStateWithLifecycle()
    val scheduleState by scheduleViewModel.uiState.collectAsStateWithLifecycle()

    if (showDeveloperDialog) {
        DeveloperInfoDialog(onDismiss = { showDeveloperDialog = false })
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "PontoSync",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showDeveloperDialog = true
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Sobre o Desenvolvedor"
                        )
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedTab = 0
                    },
                    icon = { Icon(Icons.Default.Dashboard, contentDescription = null) },
                    label = { Text("Saldo") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedTab = 1
                    },
                    icon = { Icon(Icons.Default.UploadFile, contentDescription = null) },
                    label = { Text("Importar") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedTab = 2
                    },
                    icon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                    label = { Text("Agenda") }
                )
            }
        }
    ) { innerPadding ->
        when (selectedTab) {
            0 -> DashboardScreen(
                uiState = dashboardState,
                onToggleMonth = dashboardViewModel::toggleExpandMonth,
                onDeleteMonth = dashboardViewModel::deleteTimeCard,
                onDeleteCompensation = dashboardViewModel::deleteCompensation,
                onNavigateToSchedule = { selectedTab = 2 },
                onNavigateToImport = { selectedTab = 1 },
                modifier = Modifier.padding(innerPadding)
            )
            1 -> ImportScreen(
                uiState = importState,
                onImportPdfBytes = importViewModel::importPdfBytes,
                onImportAllSamples = importViewModel::importAllFiveSamples,
                onToggleInspectMonth = importViewModel::toggleInspectMonth,
                onDeleteMonth = importViewModel::deleteTimeCard,
                modifier = Modifier.padding(innerPadding)
            )
            2 -> ScheduleCompensationScreen(
                uiState = scheduleState,
                onChangeMonth = scheduleViewModel::changeCalendarMonth,
                onToggleDate = scheduleViewModel::toggleCalendarDate,
                onSelectShiftPeriod = scheduleViewModel::selectShiftPeriod,
                onSubmitSchedule = scheduleViewModel::submitCompensationRequest,
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

@Composable
private fun DeveloperInfoDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.VerifiedUser,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "${DeveloperProfile.APP_NAME} v${DeveloperProfile.VERSION_NAME}",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Desenvolvedor Responsável",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = DeveloperProfile.DEVELOPER_NAME,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = DeveloperProfile.DEVELOPER_ROLE,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "Localidade: ${DeveloperProfile.DEVELOPER_LOCATION}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "E-mail: ${DeveloperProfile.DEVELOPER_EMAIL}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                )
                Text(
                    text = "GitHub: ${DeveloperProfile.DEVELOPER_GITHUB}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = DeveloperProfile.PRIVACY_SUMMARY,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${DeveloperProfile.DEVELOPER_EMAIL}"))
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Contato")
                    }
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(DeveloperProfile.DEVELOPER_GITHUB))
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("GitHub")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar")
            }
        }
    )
}
