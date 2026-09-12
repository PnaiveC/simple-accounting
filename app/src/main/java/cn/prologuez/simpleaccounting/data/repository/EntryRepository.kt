package cn.prologuez.simpleaccounting.data.repository

import cn.prologuez.simpleaccounting.data.local.dao.EntryDao
import cn.prologuez.simpleaccounting.data.local.entity.EntryEntity
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.firstEpochDay
import cn.prologuez.simpleaccounting.domain.lastEpochDay
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow

/**
 * 账目仓库：界面只跟它打交道，不直接碰 DAO。
 */
class EntryRepository(
    private val entryDao: EntryDao,
    private val now: () -> Long = System::currentTimeMillis,
) {

    /** 观察某个月的账目，列表变化会自动推送给界面。 */
    fun observeMonth(month: YearMonth): Flow<List<EntryEntity>> =
        entryDao.observeBetween(month.firstEpochDay(), month.lastEpochDay())

    suspend fun getMonth(month: YearMonth): List<EntryEntity> =
        entryDao.getBetween(month.firstEpochDay(), month.lastEpochDay())

    suspend fun getById(id: Long): EntryEntity? = entryDao.getById(id)

    /** 全部账目，按时间正序；CSV 备份使用。 */
    suspend fun getAll(): List<EntryEntity> = entryDao.getAll()

    /**
     * 新增一条账目。金额必须为正数（单位：分），方向由 [type] 决定。
     *
     * @return 新账目的 id
     */
    suspend fun add(
        type: EntryType,
        amountCents: Long,
        categoryId: Long,
        occurredOn: LocalDate,
        note: String = "",
    ): Long {
        require(amountCents > 0L) { "金额必须大于 0：$amountCents" }
        val timestamp = now()
        return entryDao.insert(
            EntryEntity(
                amountCents = amountCents,
                type = type.code,
                categoryId = categoryId,
                note = note,
                occurredOn = occurredOn.toEpochDay(),
                createdAt = timestamp,
                updatedAt = timestamp,
            ),
        )
    }

    /** 修改已有账目（金额 / 分类 / 描述 / 日期 / 收支类型）。 */
    suspend fun update(
        entryId: Long,
        type: EntryType,
        amountCents: Long,
        categoryId: Long,
        occurredOn: LocalDate,
        note: String,
    ) {
        require(amountCents > 0L) { "金额必须大于 0：$amountCents" }
        val existing = requireNotNull(entryDao.getById(entryId)) { "账目不存在：$entryId" }
        entryDao.update(
            existing.copy(
                amountCents = amountCents,
                type = type.code,
                categoryId = categoryId,
                note = note,
                occurredOn = occurredOn.toEpochDay(),
                updatedAt = now(),
            ),
        )
    }

    suspend fun delete(entryId: Long) = entryDao.deleteById(entryId)

    /** 批量删除（长按多选后用）。空列表直接返回，不发无用 SQL。 */
    suspend fun delete(entryIds: List<Long>) {
        if (entryIds.isEmpty()) return
        entryDao.deleteByIds(entryIds)
    }
}
