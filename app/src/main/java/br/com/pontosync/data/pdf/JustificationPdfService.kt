package br.com.pontosync.data.pdf

import android.content.Context
import br.com.pontosync.domain.model.JustificationDocument
import br.com.pontosync.domain.model.JustificationFortnight
import br.com.pontosync.domain.model.JustificationPdfLayout
import br.com.pontosync.domain.model.JustificationRow
import br.com.pontosync.domain.model.JustificationType
import br.com.pontosync.domain.usecase.JustificationRulesEngine
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate

interface JustificationPdfService {
    suspend fun extractPagesText(pdfBytes: ByteArray): Result<List<String>>
    suspend fun generateFilledPdf(
        originalPdfBytes: ByteArray,
        document: JustificationDocument,
        fillDate: LocalDate,
        fortnight: JustificationFortnight = JustificationFortnight.FIRST,
        firstFortnightCutoff: LocalDate? = null
    ): Result<ByteArray>
}

class AndroidPdfBoxJustificationPdfService(
    private val appContext: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : JustificationPdfService {

    @Volatile
    private var initialized = false

    private fun ensureInit() {
        if (!initialized) {
            PDFBoxResourceLoader.init(appContext)
            initialized = true
        }
    }

    override suspend fun extractPagesText(pdfBytes: ByteArray): Result<List<String>> =
        withContext(ioDispatcher) {
            runCatching {
                ensureInit()
                ByteArrayInputStream(pdfBytes).use { input ->
                    PDDocument.load(input).use { doc ->
                        val totalPages = doc.numberOfPages
                        val pages = mutableListOf<String>()
                        for (pageNum in 1..totalPages) {
                            val stripper = PDFTextStripper().apply {
                                sortByPosition = true
                                startPage = pageNum
                                endPage = pageNum
                            }
                            pages.add(stripper.getText(doc))
                        }
                        pages
                    }
                }
            }
        }

    override suspend fun generateFilledPdf(
        originalPdfBytes: ByteArray,
        document: JustificationDocument,
        fillDate: LocalDate,
        fortnight: JustificationFortnight,
        firstFortnightCutoff: LocalDate?
    ): Result<ByteArray> = withContext(ioDispatcher) {
        runCatching {
            ensureInit()
            val rowsByPage = document.rows
                .filter {
                    JustificationRulesEngine.requiresJustification(
                        row = it,
                        fillDate = fillDate,
                        fortnight = fortnight,
                        firstFortnightCutoff = firstFortnightCutoff
                    )
                }
                .groupBy { it.pageIndex }

            ByteArrayInputStream(originalPdfBytes).use { input ->
                PDDocument.load(input).use { pdfDoc ->
                    rowsByPage.forEach { (pageIndex, pageRows) ->
                        if (pageIndex in 0 until pdfDoc.numberOfPages) {
                            stampPageRows(pdfDoc, pageIndex, document, pageRows)
                        }
                    }
                    val out = ByteArrayOutputStream()
                    pdfDoc.save(out)
                    out.toByteArray()
                }
            }
        }
    }

    private fun stampPageRows(
        pdfDoc: PDDocument,
        pageIndex: Int,
        document: JustificationDocument,
        rows: List<JustificationRow>
    ) {
        val page = pdfDoc.getPage(pageIndex)
        val font = PDType1Font.HELVETICA
        PDPageContentStream(
            pdfDoc,
            page,
            PDPageContentStream.AppendMode.APPEND,
            true,
            true
        ).use { stream ->
            // Tinta azul-escura discreta de preenchimento documental
            stream.setNonStrokingColor(18, 34, 64)
            for (row in rows) {
                val rowBottomY = JustificationPdfLayout.rowBottomY(row.rowIndexOnPage)
                if (row.type == JustificationType.IMPAR) {
                    stampMissingPunches(stream, font, row, rowBottomY)
                }
                val finalMotivo = JustificationRulesEngine.buildPdfMotivo(row, document)
                if (finalMotivo.isNotBlank()) {
                    stampMotivo(stream, font, finalMotivo, rowBottomY)
                }
            }
        }
    }

    private fun stampMissingPunches(
        stream: PDPageContentStream,
        font: PDType1Font,
        row: JustificationRow,
        rowBottomY: Float
    ) {
        row.missingPunches.forEach { (slotIndex, rawTime) ->
            val time = rawTime.trim()
            if (JustificationRulesEngine.isValidTimeFormat(time)) {
                val x = JustificationPdfLayout.marcacaoX(slotIndex)
                val y = rowBottomY + JustificationPdfLayout.SINGLE_LINE_OFFSET_Y
                stream.beginText()
                stream.setFont(font, JustificationPdfLayout.MARCACAO_FONT_SIZE)
                stream.newLineAtOffset(x, y)
                stream.showText(time)
                stream.endText()
            }
        }
    }

    private fun stampMotivo(
        stream: PDPageContentStream,
        font: PDType1Font,
        reason: String,
        rowBottomY: Float
    ) {
        val lines = JustificationPdfLayout.wrapMotivoText(reason)
        if (lines.isEmpty()) return

        if (lines.size == 1) {
            stream.beginText()
            stream.setFont(font, JustificationPdfLayout.SINGLE_LINE_FONT_SIZE)
            stream.newLineAtOffset(
                JustificationPdfLayout.MOTIVO_START_X,
                rowBottomY + JustificationPdfLayout.SINGLE_LINE_OFFSET_Y
            )
            stream.showText(lines[0])
            stream.endText()
        } else {
            stream.beginText()
            stream.setFont(font, JustificationPdfLayout.TWO_LINE_FONT_SIZE)
            stream.newLineAtOffset(
                JustificationPdfLayout.MOTIVO_START_X,
                rowBottomY + JustificationPdfLayout.TWO_LINE_TOP_OFFSET_Y
            )
            stream.showText(lines[0])
            stream.endText()

            stream.beginText()
            stream.setFont(font, JustificationPdfLayout.TWO_LINE_FONT_SIZE)
            stream.newLineAtOffset(
                JustificationPdfLayout.MOTIVO_START_X,
                rowBottomY + JustificationPdfLayout.TWO_LINE_BOTTOM_OFFSET_Y
            )
            stream.showText(lines[1])
            stream.endText()
        }
    }
}
