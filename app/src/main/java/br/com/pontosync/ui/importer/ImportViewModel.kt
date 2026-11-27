package br.com.pontosync.ui.importer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.pontosync.domain.model.TimeCardSheet
import br.com.pontosync.domain.parser.EspelhoPontoTextParser
import br.com.pontosync.domain.parser.SampleEspelhoFixtures
import br.com.pontosync.domain.repository.TimeCardRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ImportUiState(
    val rawInputText: String = "",
    val previewSheet: TimeCardSheet? = null,
    val importedSheets: List<TimeCardSheet> = emptyList(),
    val expandedYearMonth: String? = null,
    val isLoading: Boolean = false,
    val statusMessage: String? = null,
    val isError: Boolean = false
)

class ImportViewModel(
    private val timeCardRepository: TimeCardRepository,
    private val parser: EspelhoPontoTextParser = EspelhoPontoTextParser()
) : ViewModel() {

    private val localState = MutableStateFlow(ImportUiState())

    val uiState: StateFlow<ImportUiState> = combine(
        localState,
        timeCardRepository.observeTimeCards()
    ) { state, savedSheets ->
        val sorted = savedSheets.sortedByDescending { it.referenceYearMonth }
        state.copy(
            importedSheets = sorted,
            previewSheet = state.previewSheet ?: sorted.firstOrNull()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ImportUiState()
    )

    fun onRawTextChanged(newText: String) {
        localState.update { it.copy(rawInputText = newText, statusMessage = null, isError = false) }
    }

    fun parseCurrentText() {
        val text = localState.value.rawInputText
        parser.parse(text).fold(
            onSuccess = { sheet ->
                localState.update {
                    it.copy(
                        previewSheet = sheet,
                        expandedYearMonth = sheet.referenceYearMonth,
                        statusMessage = "Competência ${sheet.referenceYearMonth} extraída (${sheet.dailyPunches.size} dias).",
                        isError = false
                    )
                }
            },
            onFailure = { error ->
                localState.update {
                    it.copy(
                        previewSheet = null,
                        statusMessage = error.message ?: "Falha ao analisar espelho.",
                        isError = true
                    )
                }
            }
        )
    }

    fun importPdfBytes(bytes: ByteArray) {
        viewModelScope.launch {
            localState.update { it.copy(isLoading = true, statusMessage = "Lendo PDF...", isError = false) }
            timeCardRepository.extractAndParsePdfBytes(bytes).fold(
                onSuccess = { sheet ->
                    timeCardRepository.saveTimeCard(sheet)
                    localState.update {
                        it.copy(
                            isLoading = false,
                            previewSheet = sheet,
                            expandedYearMonth = sheet.referenceYearMonth,
                            statusMessage = "Espelho ${sheet.referenceYearMonth} importado e salvo para conferência!",
                            isError = false
                        )
                    }
                },
                onFailure = { error ->
                    localState.update {
                        it.copy(
                            isLoading = false,
                            statusMessage = "Erro ao ler PDF: ${error.message}",
                            isError = true
                        )
                    }
                }
            )
        }
    }

    fun loadSampleFixture(rawText: String) {
        localState.update { it.copy(rawInputText = rawText) }
        parseCurrentText()
        confirmAndSavePreview()
    }

    fun confirmAndSavePreview() {
        val sheet = localState.value.previewSheet ?: return
        viewModelScope.launch {
            timeCardRepository.saveTimeCard(sheet)
            localState.update {
                it.copy(
                    statusMessage = "Competência ${sheet.referenceYearMonth} salva!",
                    isError = false
                )
            }
        }
    }

    fun toggleInspectMonth(yearMonth: String) {
        localState.update {
            val next = if (it.expandedYearMonth == yearMonth) null else yearMonth
            val selectedSheet = uiState.value.importedSheets.firstOrNull { s -> s.referenceYearMonth == yearMonth }
                ?: it.previewSheet
            it.copy(expandedYearMonth = next, previewSheet = selectedSheet)
        }
    }

    fun deleteTimeCard(yearMonth: String) {
        viewModelScope.launch {
            timeCardRepository.deleteTimeCard(yearMonth)
        }
    }

    fun importAllFiveSamples() {
        viewModelScope.launch {
            localState.update { it.copy(isLoading = true, isError = false) }
            var lastSheet: TimeCardSheet? = null
            var count = 0
            SampleEspelhoFixtures.ALL_SAMPLES.forEach { (_, text) ->
                parser.parse(text).onSuccess { sheet ->
                    timeCardRepository.saveTimeCard(sheet)
                    lastSheet = sheet
                    count++
                }
            }
            localState.update {
                it.copy(
                    isLoading = false,
                    previewSheet = lastSheet,
                    expandedYearMonth = lastSheet?.referenceYearMonth,
                    statusMessage = "$count espelhos (05/2026 a 09/2026) importados para conferência!",
                    isError = false
                )
            }
        }
    }
}
