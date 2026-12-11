package br.com.pontosync.data.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import br.com.pontosync.MainActivity
import br.com.pontosync.R

object PunchReminderNotificationHelper {

    const val CHANNEL_ID = "pontosync_punch_reminders"
    private const val CHANNEL_NAME = "Lembretes de marcação de ponto"
    private const val CHANNEL_DESC = "Alertas nos horários da sua escala para registrar o ponto no PontoWeb."
    const val NOTIFICATION_ID_REMINDER = 4101
    const val NOTIFICATION_ID_TEST = 4102

    const val EXTRA_OPEN_PONTO_TAB = "br.com.pontosync.extra.OPEN_PONTO_TAB"
    const val EXTRA_OPEN_PONTO_WEB = "br.com.pontosync.extra.OPEN_PONTO_WEB"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = CHANNEL_DESC
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showPunchReminder(
        context: Context,
        slotTitle: String,
        expectedTime: String,
        leadMinutes: Int,
        isTest: Boolean = false
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)

        val openPortalIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_PONTO_TAB, true)
            putExtra(EXTRA_OPEN_PONTO_WEB, true)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            if (isTest) 4202 else 4201,
            openPortalIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isTest) {
            "Teste: Hora de marcar o ponto"
        } else {
            "Hora de marcar o ponto · $slotTitle"
        }
        val body = when {
            isTest -> "Toque para abrir o PontoWeb integrado e coletar seu comprovante automaticamente."
            leadMinutes > 0 -> "Batida prevista às $expectedTime (aviso com $leadMinutes min de antecedência). Toque para abrir o PontoWeb."
            else -> "Batida prevista às $expectedTime. Toque para abrir o PontoWeb e coletar o comprovante."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .addAction(
                0,
                "Abrir PontoWeb",
                contentPendingIntent
            )
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(
                if (isTest) NOTIFICATION_ID_TEST else NOTIFICATION_ID_REMINDER,
                notification
            )
        }
    }
}
