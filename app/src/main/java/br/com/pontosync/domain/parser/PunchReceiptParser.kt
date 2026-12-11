package br.com.pontosync.domain.parser

import br.com.pontosync.domain.model.PunchReceipt
import br.com.pontosync.domain.model.PunchReceiptSource
import java.time.LocalDate

/**
 * Parser determinístico puro para Comprovantes de Registro de Ponto do Trabalhador
 * (Portaria 671 / REP-P — PontoWeb Senac).
 *
 * Suporta:
 * 1. Comprovante individual capturado da tela (WebView/DOM) ou PDF avulso.
 * 2. PDF em grade com múltiplos comprovantes por página (ex.: 3x3 por página),
 *    tanto em ordem de fluxo (sortByPosition=false) quanto mesclado por linha (sortByPosition=true).
 */
class PunchReceiptParser {

    private val headerSplitRegex = Regex("""(?i)(?=COMPROVANTE\s+DE\s+REGISTRO\s+DE)""")
    private val cnpjRegex = Regex("""(?i)CNPJ(?:/CPF)?:\s*([0-9./-]+)""")
    private val nameRegex = Regex("""(?i)NOME:\s*([^\r\n]+)""")
    private val cpfRegex = Regex("""(?i)CPF:\s*([0-9.-]+)""")
    private val nsrRegex = Regex("""(?i)NSR:\s*(\d+)""")
    private val dateTimeRegex = Regex("""(\d{2}/\d{2}/\d{4})\s+(\d{2}:\d{2})""")
    private val inpiRegex = Regex("""(?i)INPI:\s*(\d+)""")
    private val hexLineRegex = Regex("""^[0-9a-fA-F]{8,}$""")

    fun parse(
        rawText: String,
        source: PunchReceiptSource = PunchReceiptSource.PDF_IMPORT,
        capturedAtEpochMillis: Long = 0L
    ): Result<List<PunchReceipt>> = runCatching {
        require(rawText.isNotBlank()) {
            "Texto do comprovante de ponto está vazio."
        }

        val normalized = rawText
            .replace("\r\n", "\n")
            .replace('\r', '\n')

        val blockReceipts = parseSequentialBlocks(normalized, source, capturedAtEpochMillis)
        val totalNsrs = nsrRegex.findAll(normalized).count()

        val finalReceipts = if (blockReceipts.size >= totalNsrs && blockReceipts.isNotEmpty()) {
            blockReceipts
        } else {
            val columnAligned = parseColumnInterleaved(normalized, source, capturedAtEpochMillis)
            if (columnAligned.size > blockReceipts.size) columnAligned else blockReceipts
        }

        val deduplicated = finalReceipts
            .distinctBy { it.nsr }
            .sortedWith(compareBy<PunchReceipt>({ it.isoDate }, { it.time }, { it.nsr }))

        require(deduplicated.isNotEmpty()) {
            "Nenhum comprovante de registro de ponto (NSR + data/hora) encontrado."
        }

        deduplicated
    }

    private fun parseSequentialBlocks(
        text: String,
        source: PunchReceiptSource,
        capturedAtEpochMillis: Long
    ): List<PunchReceipt> {
        val segments = text.split(headerSplitRegex).filter { it.isNotBlank() }
        val results = mutableListOf<PunchReceipt>()

        for (segment in segments) {
            val nsrsInBlock = nsrRegex.findAll(segment).toList()
            val dateTimesInBlock = dateTimeRegex.findAll(segment).toList()
            // Se um bloco tiver múltiplos NSRs misturados na mesma linha (3 colunas), deixa para o parser colunar
            if (nsrsInBlock.size != 1 || dateTimesInBlock.isEmpty()) continue

            val nsr = nsrsInBlock.first().groupValues[1].trim()
            val dtMatch = dateTimesInBlock.first()
            val isoDate = parseBrDateToIso(dtMatch.groupValues[1]) ?: continue
            val time = dtMatch.groupValues[2].trim()

            val cnpj = cnpjRegex.find(segment)?.groupValues?.get(1)?.trim().orEmpty()
            val name = nameRegex.find(segment)?.groupValues?.get(1)?.trim().orEmpty()
            val cpf = cpfRegex.find(segment)?.groupValues?.get(1)?.trim().orEmpty()
            val inpi = inpiRegex.find(segment)?.groupValues?.get(1)?.trim().orEmpty()
            val (employerName, location) = extractEmployerAndLocation(segment)
            val authHash = extractAuthHashAfterInpi(segment)

            results.add(
                PunchReceipt(
                    nsr = nsr,
                    isoDate = isoDate,
                    time = time,
                    employerName = employerName,
                    employerCnpj = cnpj,
                    location = location,
                    employeeName = name,
                    employeeCpf = cpf,
                    inpi = inpi,
                    authHash = authHash,
                    source = source,
                    capturedAtEpochMillis = capturedAtEpochMillis
                )
            )
        }
        return results
    }

    /**
     * Fallback para texto extraído com sortByPosition=true em PDFs de múltiplas colunas,
     * onde 2 ou 3 comprovantes compartilham as mesmas linhas horizontais.
     */
    private fun parseColumnInterleaved(
        text: String,
        source: PunchReceiptSource,
        capturedAtEpochMillis: Long
    ): List<PunchReceipt> {
        val nsrs = nsrRegex.findAll(text).map { it.groupValues[1].trim() }.toList()
        val dateTimes = dateTimeRegex.findAll(text).mapNotNull { match ->
            val iso = parseBrDateToIso(match.groupValues[1]) ?: return@mapNotNull null
            iso to match.groupValues[2].trim()
        }.toList()

        if (nsrs.isEmpty() || dateTimes.isEmpty()) return emptyList()

        val sharedCnpj = cnpjRegex.find(text)?.groupValues?.get(1)?.trim().orEmpty()
        val sharedCpf = cpfRegex.find(text)?.groupValues?.get(1)?.trim().orEmpty()
        val sharedInpi = inpiRegex.find(text)?.groupValues?.get(1)?.trim().orEmpty()
        val sharedName = extractSingleNameFromLine(nameRegex.find(text)?.groupValues?.get(1).orEmpty())

        val count = minOf(nsrs.size, dateTimes.size)
        return (0 until count).map { idx ->
            val (isoDate, time) = dateTimes[idx]
            PunchReceipt(
                nsr = nsrs[idx],
                isoDate = isoDate,
                time = time,
                employerCnpj = sharedCnpj,
                employeeName = sharedName,
                employeeCpf = sharedCpf,
                inpi = sharedInpi,
                source = source,
                capturedAtEpochMillis = capturedAtEpochMillis
            )
        }
    }

    private fun extractEmployerAndLocation(block: String): Pair<String, String> {
        val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val workerIdx = lines.indexOfFirst { it.contains("TRABALHADOR", ignoreCase = true) }
        val cnpjIdx = lines.indexOfFirst { it.startsWith("CNPJ", ignoreCase = true) }
        val nameIdx = lines.indexOfFirst { it.startsWith("NOME:", ignoreCase = true) }

        val employer = if (workerIdx >= 0 && cnpjIdx > workerIdx) {
            lines.subList(workerIdx + 1, cnpjIdx).joinToString(" ").replace(Regex("""\s+"""), " ").trim()
        } else {
            ""
        }

        val location = if (cnpjIdx >= 0 && nameIdx > cnpjIdx) {
            lines.subList(cnpjIdx + 1, nameIdx).joinToString(" ").replace(Regex("""\s+"""), " ").trim()
        } else {
            ""
        }

        return employer to location
    }

    private fun extractAuthHashAfterInpi(block: String): String {
        val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val inpiIdx = lines.indexOfFirst { it.startsWith("INPI:", ignoreCase = true) }
        if (inpiIdx < 0) return ""

        val hexBuilder = StringBuilder()
        for (i in (inpiIdx + 1) until lines.size) {
            val token = lines[i].replace(" ", "")
            if (hexLineRegex.matches(token)) {
                hexBuilder.append(token.lowercase())
                if (hexBuilder.length >= 64) break
            } else if (hexBuilder.isNotEmpty()) {
                break
            }
        }
        return hexBuilder.toString().take(64)
    }

    private fun extractSingleNameFromLine(rawName: String): String {
        val trimmed = rawName.trim()
        val secondOccurrence = trimmed.indexOf("NOME:", ignoreCase = true)
        return if (secondOccurrence > 0) trimmed.substring(0, secondOccurrence).trim() else trimmed
    }

    private fun parseBrDateToIso(brDate: String): String? {
        val parts = brDate.trim().split("/")
        if (parts.size != 3) return null
        val day = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
        val year = parts[2].toIntOrNull() ?: return null
        return runCatching { LocalDate.of(year, month, day).toString() }.getOrNull()
    }
}
