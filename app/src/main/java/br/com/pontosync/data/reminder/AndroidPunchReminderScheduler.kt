package br.com.pontosync.data.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import br.com.pontosync.domain.model.NextPunchReminder
import br.com.pontosync.domain.repository.CompensationRepository
import br.com.pontosync.domain.repository.HolidayRepository
import br.com.pontosync.domain.repository.PunchReceiptRepository
import br.com.pontosync.domain.repository.PunchReminderConfigRepository
import br.com.pontosync.domain.repository.PunchReminderController
import br.com.pontosync.domain.usecase.ComputeNextPunchReminderUseCase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Agendador Android via AlarmManager para lembretes nos horários da escala ativa.
 * Toda consulta a Room/SharedPreferences ocorre em Dispatchers.IO.
 */
class AndroidPunchReminderScheduler(
    private val appContext: Context,
    private val configRepository: PunchReminderConfigRepository,
    private val receiptRepository: PunchReceiptRepository,
    private val holidayRepository: HolidayRepository,
    private val compensationRepository: CompensationRepository,
    private val computeUseCase: ComputeNextPunchReminderUseCase = ComputeNextPunchReminderUseCase(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : PunchReminderController {

    override suspend fun rescheduleNextReminder(): NextPunchReminder? = withContext(ioDispatcher) {
        val config = configRepository.getConfig()
        if (!config.enabled) {
            cancelReminders()
            return@withContext null
        }

        val now = LocalDateTime.now()
        val receipts = receiptRepository.getAllReceipts()
        val currentYearHolidays = runCatching {
            holidayRepository.observeHolidaysForYear(now.year).first()
        }.getOrDefault(emptyList())
        val nextYearHolidays = if (now.monthValue == 12) {
            runCatching { holidayRepository.observeHolidaysForYear(now.year + 1).first() }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        val holidaysMap = (currentYearHolidays + nextYearHolidays).associateBy { it.date }
        val compensationsMap = runCatching {
            compensationRepository.observeCompensations().first().associateBy { it.targetDate }
        }.getOrDefault(emptyMap())

        val next = computeUseCase.computeNextReminder(
            now = now,
            config = config,
            collectedReceipts = receipts,
            holidaysByIsoDate = holidaysMap,
            compensationsByIsoDate = compensationsMap
        )

        if (next == null) {
            cancelReminders()
            return@withContext null
        }

        scheduleAlarm(next)
        next
    }

    override fun cancelReminders() {
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = buildAlarmPendingIntent(
            slotTitle = "",
            expectedTime = "",
            leadMinutes = 0,
            flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    override fun sendTestNotification() {
        PunchReminderNotificationHelper.showPunchReminder(
            context = appContext,
            slotTitle = "Entrada",
            expectedTime = "13:30",
            leadMinutes = 5,
            isTest = true
        )
    }

    private fun scheduleAlarm(reminder: NextPunchReminder) {
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerMillis = reminder.triggerDateTime
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        val pendingIntent = buildAlarmPendingIntent(
            slotTitle = reminder.slotLabel.title,
            expectedTime = reminder.expectedTimeFormatted,
            leadMinutes = reminder.leadMinutes,
            flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        ) ?: return

        val canScheduleExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        if (canScheduleExact) {
            runCatching {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerMillis,
                    pendingIntent
                )
            }.onFailure {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerMillis,
                    pendingIntent
                )
            }
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerMillis,
                pendingIntent
            )
        }
    }

    private fun buildAlarmPendingIntent(
        slotTitle: String,
        expectedTime: String,
        leadMinutes: Int,
        flags: Int
    ): PendingIntent? {
        val intent = Intent(appContext, PunchReminderReceiver::class.java).apply {
            action = PunchReminderReceiver.ACTION_TRIGGER_PUNCH_REMINDER
            putExtra(PunchReminderReceiver.EXTRA_SLOT_TITLE, slotTitle)
            putExtra(PunchReminderReceiver.EXTRA_EXPECTED_TIME, expectedTime)
            putExtra(PunchReminderReceiver.EXTRA_LEAD_MINUTES, leadMinutes)
        }
        return PendingIntent.getBroadcast(appContext, REQUEST_CODE_ALARM, intent, flags)
    }

    companion object {
        private const val REQUEST_CODE_ALARM = 4100
    }
}

class NoOpPunchReminderController(
    private val nextReminderProvider: suspend () -> NextPunchReminder? = { null }
) : PunchReminderController {
    var rescheduleCount: Int = 0
    var cancelCount: Int = 0
    var testNotificationCount: Int = 0

    override suspend fun rescheduleNextReminder(): NextPunchReminder? {
        rescheduleCount++
        return nextReminderProvider()
    }

    override fun cancelReminders() {
        cancelCount++
    }

    override fun sendTestNotification() {
        testNotificationCount++
    }
}
