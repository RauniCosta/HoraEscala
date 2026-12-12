package br.com.pontosync.data.pdf

import android.content.Context
import br.com.pontosync.domain.model.DetectedPdfDocumentType
import br.com.pontosync.domain.model.GeneratedOfficialLetter
import br.com.pontosync.domain.model.JustificationPdfLayout
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

interface OfficialLetterPdfService {
    suspend fun renderLetterPdf(letter: GeneratedOfficialLetter): Result<ByteArray>
}

/**
 * Classificador puro que identifica automaticamente se um PDF é:
 * - Comprovantes PontoWeb (Portaria 671)
 * - Relatório de Justificativa de Ponto (RVE0202R)
 * - Espelho de Ponto oficial (verbas V003/V154/D036/C502)
 */
object PdfDocumentTypeDetector {
    fun detectFromText(rawText: String): DetectedPdfDocumentType {
        val text = rawText.trim()
        if (text.isBlank()) return DetectedPdfDocumentType.UNKNOWN

        val hasReceiptHeader = text.contains("COMPROVANTE DE REGISTRO DE", ignoreCase = true) ||
            (Regex("""(?i)NSR:\s*\d+""").containsMatchIn(text) && Regex("""(?i)INPI:\s*\d+""").containsMatchIn(text))
        if (hasReceiptHeader) return DetectedPdfDocumentType.PUNCH_RECEIPTS

        val hasJustificationSignature = text.contains("RVE0202R", ignoreCase = true) ||
            (text.contains("Justificativa", ignoreCase = true) &&
                Regex("""\d{2}/\d{2}/\d{2}\s+(DOM|SEG|TER|QUA|QUI|SEX|SAB)""").containsMatchIn(text))
        if (hasJustificationSignature) return DetectedPdfDocumentType.JUSTIFICATION_REPORT

        val hasTimeCardSignature = text.contains("ESPELHO", ignoreCase = true) ||
            Regex("""\b(V003|V154|D036|C502)\b""").containsMatchIn(text)
        if (hasTimeCardSignature) return DetectedPdfDocumentType.ESPELHO_PONTO

        return DetectedPdfDocumentType.UNKNOWN
    }
}

/**
 * Renderiza cartas oficiais (Modelos 1, 2 e 3) em documento A4 formal (Helvetica 11pt, WinAnsi)
 * pronto para assinatura ou envio via e-mail/compartilhamento em Dispatchers.IO.
 */
class AndroidPdfBoxOfficialLetterPdfService(
    private val appContext: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : OfficialLetterPdfService {

    @Volatile
    private var initialized = false

    private fun ensureInit() {
        if (!initialized) {
            PDFBoxResourceLoader.init(appContext)
            initialized = true
        }
    }

    override suspend fun renderLetterPdf(letter: GeneratedOfficialLetter): Result<ByteArray> =
        withContext(ioDispatcher) {
            runCatching {
                ensureInit()
                PDDocument().use { doc ->
                    val page = PDPage(PDRectangle.A4)
                    doc.addPage(page)

                    val marginX = 56f
                    var cursorY = PDRectangle.A4.height - 64f
                    val lineHeight = 16.5f
                    val titleFont = PDType1Font.HELVETICA_BOLD
                    val bodyFont = PDType1Font.HELVETICA

                    val wrappedLines = mutableListOf<String>()
                    letter.bodyText.lines().forEach { paragraph ->
                        if (paragraph.isBlank()) {
                            wrappedLines.add("")
                        } else {
                            wrappedLines.addAll(wrapParagraph(paragraph, maxChars = 82))
                        }
                    }

                    PDPageContentStream(doc, page).use { stream ->
                        // Título discreto no topo
                        stream.beginText()
                        stream.setFont(titleFont, 12.5f)
                        stream.newLineAtOffset(marginX, cursorY)
                        stream.showText(JustificationPdfLayout.sanitizeForWinAnsi(letter.type.fullTitle))
                        stream.endText()

                        cursorY -= 28f

                        for (line in wrappedLines) {
                            if (cursorY < 60f) break
                            if (line.isNotEmpty()) {
                                stream.beginText()
                                stream.setFont(bodyFont, 11f)
                                stream.newLineAtOffset(marginX, cursorY)
                                stream.showText(JustificationPdfLayout.sanitizeForWinAnsi(line))
                                stream.endText()
                            }
                            cursorY -= lineHeight
                        }
                    }

                    val out = ByteArrayOutputStream()
                    doc.save(out)
                    out.toByteArray()
                }
            }
        }

    private fun wrapParagraph(text: String, maxChars: Int): List<String> {
        val clean = JustificationPdfLayout.sanitizeForWinAnsi(text)
        if (clean.length <= maxChars) return listOf(clean)

        val words = clean.split(" ")
        val lines = mutableListOf<String>()
        val current = StringBuilder()
        for (word in words) {
            val candidateLen = if (current.isEmpty()) word.length else current.length + 1 + word.length
            if (candidateLen <= maxChars || current.isEmpty()) {
                if (current.isNotEmpty()) current.append(' ')
                current.append(word)
            } else {
                lines.add(current.toString())
                current.clear()
                current.append(word)
            }
        }
        if (current.isNotEmpty()) lines.add(current.toString())
        return lines
    }
}

class FakeOfficialLetterPdfService : OfficialLetterPdfService {
    override suspend fun renderLetterPdf(letter: GeneratedOfficialLetter): Result<ByteArray> =
        Result.success("%PDF-1.4\n${letter.bodyText}".toByteArray())
}
