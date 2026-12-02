package br.com.pontosync.data.local

import android.content.Context
import br.com.pontosync.domain.repository.JustificationHistoryRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * Persistência local (SharedPreferences em Dispatchers.IO) do dia de corte da 1ª quinzena
 * por período definido pelo RH, garantindo que a 2ª quinzena ignore dias já justificados.
 */
class SharedPreferencesJustificationHistoryRepository(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : JustificationHistoryRepository {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override suspend fun getFirstFortnightCutoff(periodKey: String): LocalDate? =
        withContext(ioDispatcher) {
            val raw = prefs.getString(keyFor(periodKey), null)?.trim().orEmpty()
            if (raw.isBlank()) null else runCatching { LocalDate.parse(raw) }.getOrNull()
        }

    override suspend fun saveFirstFortnightCutoff(periodKey: String, cutoffDate: LocalDate) =
        withContext(ioDispatcher) {
            prefs.edit()
                .putString(keyFor(periodKey), cutoffDate.toString())
                .apply()
        }

    override suspend fun clearFirstFortnightCutoff(periodKey: String) =
        withContext(ioDispatcher) {
            prefs.edit()
                .remove(keyFor(periodKey))
                .apply()
        }

    private fun keyFor(periodKey: String): String = "${KEY_PREFIX}${periodKey.trim()}"

    companion object {
        private const val PREFS_NAME = "pontosync_justification_history"
        private const val KEY_PREFIX = "first_fortnight_cutoff_"
    }
}

class InMemoryJustificationHistoryRepository(
    initialCutoffs: Map<String, LocalDate> = emptyMap()
) : JustificationHistoryRepository {
    private val store = initialCutoffs.toMutableMap()

    override suspend fun getFirstFortnightCutoff(periodKey: String): LocalDate? = store[periodKey]

    override suspend fun saveFirstFortnightCutoff(periodKey: String, cutoffDate: LocalDate) {
        store[periodKey] = cutoffDate
    }

    override suspend fun clearFirstFortnightCutoff(periodKey: String) {
        store.remove(periodKey)
    }
}
