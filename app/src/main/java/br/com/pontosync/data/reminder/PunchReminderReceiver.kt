package br.com.pontosync.data.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import br.com.pontosync.domain.repository.PunchReminderController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext

/**
 * Recebe o alarme agendado pelo AlarmManager, exibe a notificação com atalho direto
 * para o PontoWeb e reagenda automaticamente a próxima marcação da escala.
 */
class PunchReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TRIGGER_PUNCH_REMINDER) return

        val slotTitle = intent.getStringExtra(EXTRA_SLOT_TITLE).orEmpty().ifBlank { "Marcação" }
        val expectedTime = intent.getStringExtra(EXTRA_EXPECTED_TIME).orEmpty()
        val leadMinutes = intent.getIntExtra(EXTRA_LEAD_MINUTES, 0)

        PunchReminderNotificationHelper.showPunchReminder(
            context = context.applicationContext,
            slotTitle = slotTitle,
            expectedTime = expectedTime,
            leadMinutes = leadMinutes,
            isTest = false
        )

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val controller = GlobalContext.getOrNull()?.getOrNull<PunchReminderController>()
                controller?.rescheduleNextReminder()
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_TRIGGER_PUNCH_REMINDER = "br.com.pontosync.action.TRIGGER_PUNCH_REMINDER"
        const val EXTRA_SLOT_TITLE = "extra_slot_title"
        const val EXTRA_EXPECTED_TIME = "extra_expected_time"
        const val EXTRA_LEAD_MINUTES = "extra_lead_minutes"
    }
}

/**
 * Reagenda os alertas de marcação de ponto após reinicialização do aparelho ou mudança de fuso/horário.
 */
class PunchReminderBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (
            action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED
        ) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val controller = GlobalContext.getOrNull()?.getOrNull<PunchReminderController>()
                controller?.rescheduleNextReminder()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
