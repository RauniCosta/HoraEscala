package br.com.pontosync.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.http.GET

data class HolidayApiDto(
    @SerializedName(value = "date", alternate = ["data"])
    val date: String? = null,
    @SerializedName(value = "title", alternate = ["name", "descricao", "feriado"])
    val title: String? = null,
    @SerializedName(value = "type", alternate = ["tipo"])
    val type: String? = null
)

interface HolidayApiService {
    @GET("national.json")
    suspend fun fetchNationalHolidays(): List<HolidayApiDto>

    companion object {
        const val BASE_URL = "https://rodriguesfas.github.io/holidays/"
    }
}
