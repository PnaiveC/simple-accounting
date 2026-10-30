package cn.prologuez.simpleaccounting.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import cn.prologuez.simpleaccounting.data.local.entity.TagEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TagDao {

    @Query("SELECT * FROM tags WHERE isArchived = 0 ORDER BY id ASC")
    fun observeAll(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags ORDER BY id ASC")
    fun observeAllIncludingArchived(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags ORDER BY id ASC")
    suspend fun getAllIncludingArchived(): List<TagEntity>

    @Query("SELECT * FROM tags WHERE id = :id")
    suspend fun getById(id: Long): TagEntity?

    @Query("SELECT * FROM tags WHERE name = :name LIMIT 1")
    suspend fun findByName(name: String): TagEntity?

    @Insert
    suspend fun insert(tag: TagEntity): Long

    @Query("UPDATE tags SET isArchived = 1 WHERE id = :id")
    suspend fun archive(id: Long)

    @Query("UPDATE tags SET isArchived = 0 WHERE id = :id")
    suspend fun restore(id: Long)

    @Query("SELECT COUNT(*) FROM tags")
    suspend fun count(): Int
}
