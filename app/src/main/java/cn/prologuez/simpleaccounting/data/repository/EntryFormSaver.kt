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
        tags.replaceEntryTags(id, draft.tagIds)
    }
}
