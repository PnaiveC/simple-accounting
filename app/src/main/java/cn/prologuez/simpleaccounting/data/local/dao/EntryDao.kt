package cn.prologuez.simpleaccounting.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import cn.prologuez.simpleaccounting.data.local.entity.EntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EntryDao {

    /** 按月查询：排序规则为「账目日期倒序 + 录入时间倒序」，最新的在最上面。 */
    @Query(
        """
        SELECT * FROM entries
        WHERE occurredOn BETWEEN :startEpochDay AND :endEpochDay
        ORDER BY occurredOn DESC, createdAt DESC, id DESC
        """,
    )
    fun observeBetween(startEpochDay: Long, endEpochDay: Long): Flow<List<EntryEntity>>

    @Query(
        """
        SELECT * FROM entries
        WHERE occurredOn BETWEEN :startEpochDay AND :endEpochDay
        ORDER BY occurredOn ASC, createdAt ASC, id ASC
        """,
    )
    fun observeBetweenAscending(
        startEpochDay: Long,
        endEpochDay: Long,
    ): Flow<List<EntryEntity>>

    @Query(
        """
        SELECT * FROM entries
        WHERE occurredOn BETWEEN :startEpochDay AND :endEpochDay
        ORDER BY occurredOn DESC, createdAt DESC, id DESC
        """,
    )
    suspend fun getBetween(startEpochDay: Long, endEpochDay: Long): List<EntryEntity>

    @Query("SELECT * FROM entries WHERE id = :id")
    suspend fun getById(id: Long): EntryEntity?

    /** CSV 导出（T8）要按时间顺序备份全部账目。 */
    @Query("SELECT * FROM entries ORDER BY occurredOn ASC, createdAt ASC, id ASC")
    suspend fun getAll(): List<EntryEntity>

    @Insert
    suspend fun insert(entry: EntryEntity): Long

    @Update
    suspend fun update(entry: EntryEntity)

    @Query("DELETE FROM entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM entries WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("SELECT COUNT(*) FROM entries")
    suspend fun count(): Int
}
