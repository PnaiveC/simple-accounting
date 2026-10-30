package cn.prologuez.simpleaccounting.data.repository

import cn.prologuez.simpleaccounting.data.local.dao.EntryTagDao
import cn.prologuez.simpleaccounting.data.local.dao.TagDao
import cn.prologuez.simpleaccounting.data.local.entity.TagEntity
import cn.prologuez.simpleaccounting.domain.Tag
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class EntryTagLink(
    val entryId: Long,
    val tagId: Long,
)

interface TagRepository {

    fun observeAllIncludingArchived(): Flow<List<Tag>>

    suspend fun getAllIncludingArchived(): List<Tag>

    suspend fun tagIdsForEntry(entryId: Long): Set<Long>

    fun observeLinksBetween(startEpochDay: Long, endEpochDay: Long): Flow<List<EntryTagLink>>

    suspend fun add(name: String): Long

    suspend fun archive(tagId: Long)

    suspend fun replaceEntryTags(entryId: Long, tagIds: Set<Long>)
}

class RoomTagRepository(
    private val tagDao: TagDao,
    private val entryTagDao: EntryTagDao,
) : TagRepository {

    override fun observeAllIncludingArchived(): Flow<List<Tag>> =
        tagDao.observeAllIncludingArchived().map { tags -> tags.map(TagEntity::toTag) }

    override suspend fun getAllIncludingArchived(): List<Tag> =
        tagDao.getAllIncludingArchived().map(TagEntity::toTag)

    override suspend fun tagIdsForEntry(entryId: Long): Set<Long> =
        entryTagDao.tagIdsForEntry(entryId).toSet()

    override fun observeLinksBetween(startEpochDay: Long, endEpochDay: Long): Flow<List<EntryTagLink>> =
        entryTagDao.observeBetween(startEpochDay, endEpochDay).map { links ->
            links.map { EntryTagLink(entryId = it.entryId, tagId = it.tagId) }
        }

    override suspend fun add(name: String): Long {
        val normalized = name.trim()
        require(normalized.isNotEmpty()) { "标签名称不能为空" }
        require(normalized.length <= MAX_TAG_NAME_LENGTH) {
            "标签名称最多 $MAX_TAG_NAME_LENGTH 个字"
        }
        val existing = tagDao.findByName(normalized)
        if (existing != null) {
            if (!existing.isArchived) throw IllegalArgumentException("标签已存在")
            tagDao.restore(existing.id)
            return existing.id
        }
        return tagDao.insert(TagEntity(name = normalized))
    }

    override suspend fun archive(tagId: Long) {
        val tag = requireNotNull(tagDao.getById(tagId)) { "标签不存在：$tagId" }
        require(!tag.isArchived) { "标签已删除" }
        tagDao.archive(tagId)
    }

    override suspend fun replaceEntryTags(entryId: Long, tagIds: Set<Long>) {
        entryTagDao.replaceForEntry(entryId, tagIds)
    }

    private companion object {
        const val MAX_TAG_NAME_LENGTH = 12
    }
}

private fun TagEntity.toTag(): Tag = Tag(id = id, name = name, isArchived = isArchived)
