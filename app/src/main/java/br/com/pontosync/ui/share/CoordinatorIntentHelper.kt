package br.com.pontosync.ui.share

import android.content.Context
import android.content.Intent
import android.net.Uri
import br.com.pontosync.domain.usecase.CoordinatorSharePayload

/**
 * Helper isolado para disparo formal de agendamento via Intent.ACTION_SEND / ACTION_SENDTO.
 * Respeita a restrição "Zero Monólitos" do AGENTS.md.
 */
object CoordinatorIntentHelper {

    fun createEmailIntent(payload: CoordinatorSharePayload): Intent {
        return Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            if (payload.recipientEmail.isNotBlank()) {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(payload.recipientEmail))
            }
            putExtra(Intent.EXTRA_SUBJECT, payload.subject)
            putExtra(Intent.EXTRA_TEXT, payload.body)
        }
    }

    fun createShareSheetIntent(payload: CoordinatorSharePayload): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            if (payload.recipientEmail.isNotBlank()) {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(payload.recipientEmail))
            }
            putExtra(Intent.EXTRA_SUBJECT, payload.subject)
            putExtra(Intent.EXTRA_TEXT, payload.body)
        }
        return Intent.createChooser(sendIntent, "Enviar Relatório para Coordenação")
    }

    fun launchCoordinatorShare(context: Context, payload: CoordinatorSharePayload) {
        val emailIntent = createEmailIntent(payload)
        val packageManager = context.packageManager
        if (emailIntent.resolveActivity(packageManager) != null) {
            context.startActivity(emailIntent)
        } else {
            context.startActivity(createShareSheetIntent(payload))
        }
    }
}
