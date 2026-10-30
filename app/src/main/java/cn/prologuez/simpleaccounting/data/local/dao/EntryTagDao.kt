package cn.prologuez.simpleaccounting.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import cn.prologuez.simpleaccounting.data.local.entity.EntryTagCrossRef
import kotlinx.coroutines.flow.Flow

@Dao
interface EntryTagDao {

    @Query("SELECT tagId FROM entry_tags WHERE entryId = :entryId ORDER BY tagId ASC")
    suspend fun tagIdsForEntry(entryId: Long): List<Long>

    @Query(
        """
        SELECT entry_tags.entryId, entry_tags.tagId
        FROM entry_tags
        INNER JOIN entries ON entries.id = entry_tags.entryId
        WHERE entries.occurredOn BETWEEN :startEpochDay AND :endEpochDay
        """,
    )
    fun observeBetween(startEpochDay: Long, endEpochDay: Long): Flow<List<EntryTagCrossRef>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(links: List<EntryTagCrossRef>)

    @Query("DELETE FROM entry_tags WHERE entryId = :entryId")
    suspend fun deleteForEntry(entryId: Long)

    @Transaction
    suspend fun replaceForEntry(entryId: Long, tagIds: Set<Long>) {
        deleteForEntry(entryId)
        if (tagIds.isNotEmpty()) {
            insertAll(tagIds.sorted().map { EntryTagCrossRef(entryId = entryId, tagId = it) })
        }
    }
}
