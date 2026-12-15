package cn.prologuez.simpleaccounting.data.repository

import androidx.room.withTransaction
import cn.prologuez.simpleaccounting.data.local.SimpleAccountingDatabase
import cn.prologuez.simpleaccounting.domain.EntryType
import java.time.LocalDate

data class EntryDraft(
    val entryId: Long?,
    val type: EntryType,
    val amountCents: Long,
    val categoryId: Long,
    val date: LocalDate,
    val note: String,
    val isOneTimeExpense: Boolean,
    val tagIds: Set<Long>,
    val planId: Long = 0,
)

fun interface EntryFormSaver {
    suspend fun save(draft: EntryDraft)
}

class RoomEntryFormSaver(
    private val database: SimpleAccountingDatabase,
    private val entries: EntryRepository,
    private val tags: TagRepository,
) : EntryFormSaver {
    override suspend fun save(draft: EntryDraft) = database.withTransaction {
        val dao = database.entryDao()
        val planId = if (draft.type == EntryType.EXPENSE) draft.planId else 0L
        if (planId != 0L && planId != -1L) {
            val plan = dao.plans().find { it.id == planId }
            require(plan != null && plan.covers(draft.date.toEpochDay()) &&
                (!plan.archived || draft.entryId?.let { dao.getById(it)?.planId } == planId)) {
                "预算已归档或日期越界，请重新选择"
            }
        }
        val id = if (draft.entryId == null) {
            entries.add(
                draft.type, draft.amountCents, draft.categoryId, draft.date, draft.note,
                draft.isOneTimeExpense,
            )
        } else {
            entries.update(
                draft.entryId, draft.type, draft.amountCents, draft.categoryId, draft.date,
                draft.note, draft.isOneTimeExpense,
            )
            draft.entryId
        }
        dao.assign(id, planId)
        tags.replaceEntryTags(id, draft.tagIds)
    }
}
