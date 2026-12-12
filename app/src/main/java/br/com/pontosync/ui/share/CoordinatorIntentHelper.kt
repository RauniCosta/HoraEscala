package br.com.pontosync.ui.share

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import br.com.pontosync.domain.usecase.CoordinatorSharePayload
import java.io.File

/**
 * Helper isolado para disparo formal de agendamento via Intent.ACTION_SEND / ACTION_SENDTO
 * e compartilhamento do PDF preenchido de justificativa via FileProvider.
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

    fun shareFilledJustificationPdf(
        context: Context,
        pdfBytes: ByteArray,
        fileName: String,
        emailPayload: CoordinatorSharePayload
    ) {
        val dir = File(context.cacheDir, "justificativas").apply { mkdirs() }
        val outFile = File(dir, fileName)
        outFile.writeBytes(pdfBytes)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            if (emailPayload.recipientEmail.isNotBlank()) {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(emailPayload.recipientEmail))
            }
            putExtra(Intent.EXTRA_SUBJECT, emailPayload.subject)
            putExtra(Intent.EXTRA_TEXT, emailPayload.body)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Enviar Justificativa Preenchida"))
    }

    fun shareOfficialLetterPdf(
        context: Context,
        pdfBytes: ByteArray,
        fileName: String,
        emailPayload: CoordinatorSharePayload
    ) {
        val dir = File(context.cacheDir, "justificativas").apply { mkdirs() }
        val outFile = File(dir, fileName)
        outFile.writeBytes(pdfBytes)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            if (emailPayload.recipientEmail.isNotBlank()) {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(emailPayload.recipientEmail))
            }
            putExtra(Intent.EXTRA_SUBJECT, emailPayload.subject)
            putExtra(Intent.EXTRA_TEXT, emailPayload.body)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Enviar Carta Oficial"))
    }
}
