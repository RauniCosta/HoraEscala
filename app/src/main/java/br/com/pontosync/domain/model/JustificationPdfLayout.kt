package br.com.pontosync.domain.model

/**
 * Geometria vetorial exata do formulário RVE0202R (MediaBox 828x612 landscape, 15 linhas/página).
 * Usada para sobrepor marcações faltantes (1ªMar..8ªMar) e o texto do campo Motivo
 * diretamente nas células originais do PDF do RH.
 */
object JustificationPdfLayout {
    const val FIRST_ROW_BOTTOM_Y = 439.88f
    const val ROW_STEP_Y = 23.23f
    const val MARCACAO_START_X = 251.84f
    const val MARCACAO_COL_WIDTH = 31.46f
    const val MARCACAO_PADDING_X = 4.2f
    const val MOTIVO_START_X = 574.5f
    const val MOTIVO_MAX_WIDTH = 235.0f

    const val SINGLE_LINE_FONT_SIZE = 7.5f
    const val TWO_LINE_FONT_SIZE = 6.8f
    const val SINGLE_LINE_OFFSET_Y = 8.6f
    const val TWO_LINE_TOP_OFFSET_Y = 13.4f
    const val TWO_LINE_BOTTOM_OFFSET_Y = 4.6f
    const val MARCACAO_FONT_SIZE = 7.5f

    // Estima conservadora de caracteres por linha para Helvetica 7.0-7.5pt em ~235pt de largura.
    const val MAX_CHARS_SINGLE_LINE = 56
    const val MAX_CHARS_PER_WRAPPED_LINE = 60

    fun rowBottomY(rowIndexOnPage: Int): Float =
        FIRST_ROW_BOTTOM_Y - (rowIndexOnPage * ROW_STEP_Y)

    /**
     * Posição X do slot de marcação (1..8 correspondente a 1ªMar..8ªMar).
     */
    fun marcacaoX(slotIndex: Int): Float {
        val clamped = slotIndex.coerceIn(1, 8)
        return MARCACAO_START_X + ((clamped - 1) * MARCACAO_COL_WIDTH) + MARCACAO_PADDING_X
    }

    /**
     * Normaliza o texto para compatibilidade garantida com WinAnsiEncoding (Helvetica Type1).
     */
    fun sanitizeForWinAnsi(raw: String): String {
        val normalized = raw
            .replace('\n', ' ')
            .replace('\r', ' ')
            .replace('\t', ' ')
            .replace('—', '-')
            .replace('–', '-')
            .replace('“', '"')
            .replace('”', '"')
            .replace('‘', '\'')
            .replace('’', '\'')
            .replace(Regex("""\s+"""), " ")
            .trim()
        return buildString(normalized.length) {
            for (ch in normalized) {
                if (ch.code in 32..255) {
                    append(ch)
                }
            }
        }
    }

    /**
     * Quebra o texto do campo Motivo em até 2 linhas limpas respeitando fronteiras de palavras.
     */
    fun wrapMotivoText(raw: String): List<String> {
        val clean = sanitizeForWinAnsi(raw)
        if (clean.isEmpty()) return emptyList()
        if (clean.length <= MAX_CHARS_SINGLE_LINE) return listOf(clean)

        val words = clean.split(" ")
        val firstLine = StringBuilder()
        val secondLine = StringBuilder()
        var fillingFirst = true

        for (word in words) {
            if (fillingFirst) {
                val candidateLen = if (firstLine.isEmpty()) word.length else firstLine.length + 1 + word.length
                if (candidateLen <= MAX_CHARS_PER_WRAPPED_LINE || firstLine.isEmpty()) {
                    if (firstLine.isNotEmpty()) firstLine.append(' ')
                    firstLine.append(word)
                } else {
                    fillingFirst = false
                    secondLine.append(word)
                }
            } else {
                val candidateLen = if (secondLine.isEmpty()) word.length else secondLine.length + 1 + word.length
                if (candidateLen <= MAX_CHARS_PER_WRAPPED_LINE) {
                    if (secondLine.isNotEmpty()) secondLine.append(' ')
                    secondLine.append(word)
                } else {
                    if (secondLine.length + 3 <= MAX_CHARS_PER_WRAPPED_LINE) {
                        secondLine.append("...")
                    }
                    break
                }
            }
        }

        return listOf(firstLine.toString(), secondLine.toString()).filter { it.isNotBlank() }
    }
}
