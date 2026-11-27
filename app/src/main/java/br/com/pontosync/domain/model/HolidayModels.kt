package br.com.pontosync.domain.model

enum class HolidayScope {
    NATIONAL,
    STATE,
    MUNICIPAL
}

data class Holiday(
    val date: String, // YYYY-MM-DD
    val name: String,
    val scope: HolidayScope,
    val stateUf: String? = null,
    val cityName: String? = null
)
