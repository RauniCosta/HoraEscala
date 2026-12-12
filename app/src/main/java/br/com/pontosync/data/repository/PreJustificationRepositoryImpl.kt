package br.com.pontosync.data.repository

import br.com.pontosync.data.local.PreJustificationDao
import br.com.pontosync.data.local.PreJustificationEntity
import br.com.pontosync.domain.model.JustificationType
import br.com.pontosync.domain.model.PreJustificationDraft
import br.com.pontosync.domain.repository.PreJustificationRepository
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class PreJustificationRepositoryImpl(
    private val dao: PreJustificationDao,
    private val gson: Gson = Gson(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : PreJustificationRepository {

    private val mapType = object : TypeToken<Map<Int, String>>() {}.type

    override fun observeDrafts(): Flow<List<PreJustificationDraft>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getAllDrafts(): List<PreJustificationDraft> = withContext(ioDispatcher) {
        dao.getAll().map { it.toDomain() }
    }

    override suspend fun saveDraft(draft: PreJustificationDraft) = withContext(ioDispatcher) {
        if (!draft.hasAnyContent) {
            dao.deleteByIsoDate(draft.isoDate)
            return@withContext
        }
        val now = if (draft.updatedAtEpochMillis > 0L) draft.updatedAtEpochMillis else System.currentTimeMillis()
        dao.upsert(
            PreJustificationEntity(
                isoDate = draft.isoDate,
                expectedType = draft.expectedType.name,
                reason = draft.reason.trim(),
                missingPunchesJson = gson.toJson(draft.missingPunches),
                balanceReason = draft.balanceReason.trim(),
                updatedAtEpochMillis = now
            )
        )
    }

    override suspend fun deleteDraft(isoDate: String) = withContext(ioDispatcher) {
        dao.deleteByIsoDate(isoDate)
    }

    private fun PreJustificationEntity.toDomain(): PreJustificationDraft {
        val parsedMissing: Map<Int, String> = runCatching {
            gson.fromJson<Map<Int, String>>(missingPunchesJson, mapType).orEmpty()
        }.getOrDefault(emptyMap())
        return PreJustificationDraft(
            isoDate = isoDate,
            expectedType = runCatching { JustificationType.valueOf(expectedType) }
                .getOrDefault(JustificationType.NONE),
            reason = reason,
            missingPunches = parsedMissing,
            balanceReason = balanceReason,
            updatedAtEpochMillis = updatedAtEpochMillis
        )
    }
}

class InMemoryPreJustificationRepository(
    initial: List<PreJustificationDraft> = emptyList()
) : PreJustificationRepository {
    private val store = MutableStateFlow(initial)

    override fun observeDrafts(): Flow<List<PreJustificationDraft>> = store.asStateFlow()

    override suspend fun getAllDrafts(): List<PreJustificationDraft> = store.value

    override suspend fun saveDraft(draft: PreJustificationDraft) {
        val current = store.value.associateBy { it.isoDate }.toMutableMap()
        if (!draft.hasAnyContent) {
            current.remove(draft.isoDate)
        } else {
            current[draft.isoDate] = draft
        }
        store.value = current.values.sortedBy { it.isoDate }
    }

    override suspend fun deleteDraft(isoDate: String) {
        store.value = store.value.filterNot { it.isoDate == isoDate }
    }
}
