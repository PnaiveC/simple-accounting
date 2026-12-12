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
 *
 * 生产实现是 [RoomEntryRepository]；`app/src/test` 里还有一份内存实现，
 * 于是 ViewModel 的行为测试不必起模拟器（见 docs/v0.2.0-tasks.md 的 S1）。
 */
interface EntryRepository {

    /** 观察某个月的账目，列表变化会自动推送给界面。 */
    fun observeMonth(month: YearMonth): Flow<List<EntryEntity>>

    /** 观察任意日期区间，供月/年报表使用。 */
    fun observeBetween(startDate: LocalDate, endDate: LocalDate): Flow<List<EntryEntity>>

    suspend fun getMonth(month: YearMonth): List<EntryEntity>

    suspend fun getById(id: Long): EntryEntity?

    /** 全部账目，按时间正序；CSV 备份使用。 */
    suspend fun getAll(): List<EntryEntity>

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
        isOneTimeExpense: Boolean = false,
    ): Long

    /** 修改已有账目（金额 / 分类 / 描述 / 日期 / 收支类型）。 */
    suspend fun update(
        entryId: Long,
        type: EntryType,
        amountCents: Long,
        categoryId: Long,
        occurredOn: LocalDate,
        note: String,
        isOneTimeExpense: Boolean? = null,
    )

    suspend fun delete(entryId: Long)

    /** 批量删除（长按多选后用）。空列表直接返回，不发无用 SQL。 */
    suspend fun delete(entryIds: List<Long>)
}

/** Room 实现：唯一的生产 adapter。 */
class RoomEntryRepository(
    private val entryDao: EntryDao,
    private val now: () -> Long = System::currentTimeMillis,
) : EntryRepository {

    override fun observeMonth(month: YearMonth): Flow<List<EntryEntity>> =
        entryDao.observeBetween(month.firstEpochDay(), month.lastEpochDay())

    override fun observeBetween(startDate: LocalDate, endDate: LocalDate): Flow<List<EntryEntity>> =
        entryDao.observeBetweenAscending(startDate.toEpochDay(), endDate.toEpochDay())

    override suspend fun getMonth(month: YearMonth): List<EntryEntity> =
        entryDao.getBetween(month.firstEpochDay(), month.lastEpochDay())

    override suspend fun getById(id: Long): EntryEntity? = entryDao.getById(id)

    override suspend fun getAll(): List<EntryEntity> = entryDao.getAll()

    override suspend fun add(
        type: EntryType,
        amountCents: Long,
        categoryId: Long,
        occurredOn: LocalDate,
        note: String,
        isOneTimeExpense: Boolean,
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
                isOneTimeExpense = type == EntryType.EXPENSE && isOneTimeExpense,
            ),
        )
    }

    override suspend fun update(
        entryId: Long,
        type: EntryType,
        amountCents: Long,
        categoryId: Long,
        occurredOn: LocalDate,
        note: String,
        isOneTimeExpense: Boolean?,
    ) {
        require(amountCents > 0L) { "金额必须大于 0：$amountCents" }
        val existing = requireNotNull(entryDao.getById(entryId)) { "账目不存在：$entryId" }
        entryDao.guardedUpdate(
            existing.copy(
                amountCents = amountCents,
                type = type.code,
                categoryId = categoryId,
                note = note,
                occurredOn = occurredOn.toEpochDay(),
                updatedAt = now(),
                isOneTimeExpense = type == EntryType.EXPENSE &&
                    (isOneTimeExpense ?: existing.isOneTimeExpense),
            ),
        )
    }

    override suspend fun delete(entryId: Long) = entryDao.guardedDelete(listOf(entryId))

    override suspend fun delete(entryIds: List<Long>) {
        if (entryIds.isEmpty()) return
        entryDao.guardedDelete(entryIds)
    }
}
