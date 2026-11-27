package br.com.pontosync.data.pdf

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream

interface PdfTextExtractor {
    suspend fun extractText(pdfBytes: ByteArray): Result<String>
}

class AndroidPdfBoxTextExtractor(
    private val appContext: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : PdfTextExtractor {

    @Volatile
    private var initialized = false

    override suspend fun extractText(pdfBytes: ByteArray): Result<String> = withContext(ioDispatcher) {
        runCatching {
            if (!initialized) {
                PDFBoxResourceLoader.init(appContext)
                initialized = true
            }
            ByteArrayInputStream(pdfBytes).use { inputStream ->
                PDDocument.load(inputStream).use { document ->
                    val stripper = PDFTextStripper().apply {
                        sortByPosition = true
                    }
                    stripper.getText(document)
                }
            }
        }
    }
}
