package br.com.pontosync.data.repository

import android.content.Context
import br.com.pontosync.data.local.PunchReceiptDao
import br.com.pontosync.data.local.PunchReceiptEntity
import br.com.pontosync.domain.model.PunchReceipt
import br.com.pontosync.domain.model.PunchReceiptSource
import br.com.pontosync.domain.parser.PunchReceiptParser
import br.com.pontosync.domain.repository.PunchReceiptRepository
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream

/**
 * Repositório Room + extrator PDFBox (em Dispatchers.IO) para Comprovantes de Ponto (Portaria 671).
 * Extrai primeiro em ordem de fluxo (sortByPosition=false) para preservar blocos de comprovantes
 * em PDFs de múltiplas colunas (3x3), com fallback automático para sortByPosition=true.
 */
class PunchReceiptRepositoryImpl(
    private val appContext: Context,
    private val dao: PunchReceiptDao,
    private val parser: PunchReceiptParser,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : PunchReceiptRepository {

    @Volatile
    private var pdfBoxInitialized = false

    private fun ensurePdfBoxInit() {
        if (!pdfBoxInitialized) {
            PDFBoxResourceLoader.init(appContext)
            pdfBoxInitialized = true
        }
    }

    override fun observeReceipts(): Flow<List<PunchReceipt>> =
        dao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override suspend fun getAllReceipts(): List<PunchReceipt> = withContext(ioDispatcher) {
        dao.getAll().map { it.toDomain() }
    }

    override suspend fun saveReceipts(receipts: List<PunchReceipt>): Int = withContext(ioDispatcher) {
        if (receipts.isEmpty()) return@withContext 0
        val existingNsrs = dao.getAllNsrs().toSet()
        val now = System.currentTimeMillis()
        val entities = receipts.distinctBy { it.nsr }.map { receipt ->
            receipt.copy(
                capturedAtEpochMillis = if (receipt.capturedAtEpochMillis > 0L) {
                    receipt.capturedAtEpochMillis
                } else {
                    now
                }
            ).toEntity()
        }
        dao.upsertAll(entities)
        entities.count { it.nsr !in existingNsrs }
    }

    override suspend fun deleteReceipt(nsr: String) = withContext(ioDispatcher) {
        dao.deleteByNsr(nsr)
    }

    override suspend fun extractAndParsePdfBytes(
        bytes: ByteArray,
        source: PunchReceiptSource
    ): Result<List<PunchReceipt>> = withContext(ioDispatcher) {
        runCatching {
            ensurePdfBoxInit()
            val now = System.currentTimeMillis()
            ByteArrayInputStream(bytes).use { input ->
                PDDocument.load(input).use { doc ->
                    val streamText = PDFTextStripper().apply {
                        sortByPosition = false
                    }.getText(doc)
                    val firstTry = parser.parse(streamText, source, now)
                    if (firstTry.isSuccess) {
                        firstTry.getOrThrow()
                    } else {
                        val sortedText = PDFTextStripper().apply {
                            sortByPosition = true
                        }.getText(doc)
                        parser.parse(sortedText, source, now).getOrThrow()
                    }
                }
            }
        }
    }

    private fun PunchReceiptEntity.toDomain(): PunchReceipt = PunchReceipt(
        nsr = nsr,
        isoDate = isoDate,
        time = time,
        employerName = employerName,
        employerCnpj = employerCnpj,
        location = location,
        employeeName = employeeName,
        employeeCpf = employeeCpf,
        inpi = inpi,
        authHash = authHash,
        source = runCatching { PunchReceiptSource.valueOf(source) }
            .getOrDefault(PunchReceiptSource.PDF_IMPORT),
        capturedAtEpochMillis = capturedAtEpochMillis
    )

    private fun PunchReceipt.toEntity(): PunchReceiptEntity = PunchReceiptEntity(
        nsr = nsr,
        isoDate = isoDate,
        time = time,
        employerName = employerName,
        employerCnpj = employerCnpj,
        location = location,
        employeeName = employeeName,
        employeeCpf = employeeCpf,
        inpi = inpi,
        authHash = authHash,
        source = source.name,
        capturedAtEpochMillis = capturedAtEpochMillis
    )
}

class InMemoryPunchReceiptRepository(
    initial: List<PunchReceipt> = emptyList(),
    private val parser: PunchReceiptParser = PunchReceiptParser()
) : PunchReceiptRepository {

    private val store = MutableStateFlow(initial)

    override fun observeReceipts(): Flow<List<PunchReceipt>> = store.asStateFlow()

    override suspend fun getAllReceipts(): List<PunchReceipt> = store.value

    override suspend fun saveReceipts(receipts: List<PunchReceipt>): Int {
        val existingByNsr = store.value.associateBy { it.nsr }.toMutableMap()
        var newlyAdded = 0
        for (receipt in receipts) {
            if (!existingByNsr.containsKey(receipt.nsr)) {
                newlyAdded++
            }
            existingByNsr[receipt.nsr] = receipt
        }
        store.value = existingByNsr.values.sortedWith(
            compareByDescending<PunchReceipt> { it.isoDate }
                .thenByDescending { it.time }
                .thenByDescending { it.nsr }
        )
        return newlyAdded
    }

    override suspend fun deleteReceipt(nsr: String) {
        store.value = store.value.filterNot { it.nsr == nsr }
    }

    override suspend fun extractAndParsePdfBytes(
        bytes: ByteArray,
        source: PunchReceiptSource
    ): Result<List<PunchReceipt>> = parser.parse(bytes.decodeToString(), source)
}
