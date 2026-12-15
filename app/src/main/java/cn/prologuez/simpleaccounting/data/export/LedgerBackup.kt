package cn.prologuez.simpleaccounting.data.export

import cn.prologuez.simpleaccounting.domain.Plan
import cn.prologuez.simpleaccounting.domain.Settlement
import cn.prologuez.simpleaccounting.domain.Scene
import cn.prologuez.simpleaccounting.domain.validatePlans
import androidx.room.withTransaction
import cn.prologuez.simpleaccounting.data.local.SimpleAccountingDatabase
import cn.prologuez.simpleaccounting.data.local.entity.BudgetEntity
import cn.prologuez.simpleaccounting.data.local.entity.CategoryBudgetEntity
import cn.prologuez.simpleaccounting.data.local.entity.CategoryEntity
import cn.prologuez.simpleaccounting.data.local.entity.EntryEntity
import cn.prologuez.simpleaccounting.data.local.entity.EntryTagCrossRef
import cn.prologuez.simpleaccounting.data.local.entity.TagEntity
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.Money
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.time.LocalDate
import java.time.YearMonth
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

class LedgerBackup(private val database: SimpleAccountingDatabase) {
    private val dao = database.ledgerBackupDao()

    suspend fun export(): ByteArray {
        val snapshot = database.withTransaction {
            Snapshot(dao.entries(), dao.categories(), dao.budgets(), dao.tags(), dao.links(), dao.limits(), dao.plans(), dao.scenes(), dao.settlements())
        }
        return snapshot.encode().toString().toByteArray(Charsets.UTF_8).also {
            require(it.size <= MAX_BYTES) { "账本超过备份文件大小上限" }
        }
    }

    /** 文件先完整解析和验证，数据库只接收通过检查的快照。 */
    suspend fun restore(source: InputStream) {
        val buffer = ByteArray(8192)
        val output = ByteArrayOutputStream()
        while (true) {
            val count = source.read(buffer)
            if (count == -1) break
            require(output.size() <= MAX_BYTES - count) { "备份文件过大" }
            output.write(buffer, 0, count)
        }
        val parser = JSONTokener(output.toString("UTF-8"))
        val snapshot = Snapshot.decode(parser.nextValue() as JSONObject)
        require(parser.nextClean() == '\u0000') { "备份文件包含额外数据" }
        snapshot.validate()
        database.withTransaction {
            dao.clearScenes()
            dao.insertScenes(snapshot.scenes)
            dao.clearSettlements()
            dao.insertSettlements(snapshot.settlements)
            dao.clearLimits()
            dao.clearEntries()
            dao.clearCategories()
            dao.clearBudgets()
            dao.clearPlans()
            dao.insertPlans(snapshot.plans)
            dao.clearTags()
            dao.insertCategories(snapshot.categories)
            dao.insertLimits(snapshot.limits)
            dao.insertEntries(snapshot.entries)
            dao.insertBudgets(snapshot.budgets)
            dao.insertTags(snapshot.tags)
            dao.insertLinks(snapshot.links)
        }
    }

    private companion object {
        const val MAX_BYTES = 32 * 1024 * 1024
    }
}

private data class Snapshot(
    val entries: List<EntryEntity>,
    val categories: List<CategoryEntity>,
    val budgets: List<BudgetEntity>,
    val tags: List<TagEntity>,
    val links: List<EntryTagCrossRef>,
    val limits: List<CategoryBudgetEntity>,
    val plans: List<Plan>,
    val scenes: List<Scene>,
    val settlements: List<Settlement>,
) {
    fun encode() = JSONObject()
        .put("scenes", scenes.rows { row(month, planId, start, end, preselect, exclude, original, suggested, confirmed) })
        .put("settlements", settlements.rows { row(id, planId, label, start, end, amount, spent, pooled, created) })
        .put("plans", plans.rows { row(id, name, cents, start, end, annual, parent, archived) })
        .put("format", FORMAT)
        .put("version", VERSION)
        .put("entries", entries.rows {
            row(id, amountCents, type, categoryId, note, occurredOn, createdAt, updatedAt, isOneTimeExpense, refundOf ?: 0L, returnKind ?: 0, planId)
        })
        .put("categories", categories.rows { row(id, name, type, sortOrder, isArchived) })
        .put("budgets", budgets.rows { row(yearMonth, amountCents) })
        .put("categoryBudgets", limits.rows { row(yearMonth, categoryId, amountCents) })
        .put("tags", tags.rows { row(id, name, isArchived) })
        .put("entryTags", links.rows { row(entryId, tagId) })

    fun validate() {
        val categoryById = categories.associateBy { it.id }
        validatePlans(plans)
        cn.prologuez.simpleaccounting.domain.validateSettlements(settlements, plans, budgets.filter { it.amountCents > 0 }.map { it.yearMonth }.toSet())
        cn.prologuez.simpleaccounting.domain.validateScenes(scenes, plans, budgets.associate { it.yearMonth to it.amountCents })
        val index = plans.associateBy { it.id }
        entries.forEach {
            require(it.planId == 0L || (it.type == EntryType.EXPENSE.code && (it.planId == -1L ||
                requireNotNull(index[it.planId]).let { p -> it.refundOf != null || p.covers(it.occurredOn) })))
        }
        val entryIds = entries.map { it.id }.toSet()
        val tagIds = tags.map { it.id }.toSet()
        require(categoryById.size == categories.size && entryIds.size == entries.size && tagIds.size == tags.size)
        require(tags.all { it.id > 0 && it.name.isNotBlank() } && tags.distinctBy { it.name }.size == tags.size)
        val types = EntryType.entries.map { it.code }
        require(categories.all { it.id > 0 && it.type in types && it.name.isNotBlank() })
        require(budgets.distinctBy { it.yearMonth }.size == budgets.size)
        budgets.forEach {
            require(YearMonth.parse(it.yearMonth).toString() == it.yearMonth && it.amountCents in 0..Money.MAX_CENTS)
        }
        require(limits.distinctBy { it.yearMonth to it.categoryId }.size == limits.size)
        limits.forEach {
            require(YearMonth.parse(it.yearMonth).toString() == it.yearMonth)
            require(categoryById[it.categoryId]?.type == EntryType.EXPENSE.code && it.amountCents in 1..Money.MAX_CENTS)
        }
        entries.forEach {
            LocalDate.ofEpochDay(it.occurredOn)
            require(it.id > 0 && it.amountCents in 1..Money.MAX_CENTS && it.type in types &&
                it.categoryId > 0 && (it.refundOf == null) == (it.returnKind == null) &&
                (!it.isOneTimeExpense || it.type == EntryType.EXPENSE.code))
        }
        val originals = entries.associateBy { it.id }
        entries.filter { it.refundOf != null }.groupBy { requireNotNull(it.refundOf) }.forEach { (id, items) ->
            cn.prologuez.simpleaccounting.data.repository.ReturnHistory(originals.getValue(id), items)
        }
        require(links.toSet().size == links.size && links.all { it.entryId in entryIds && it.tagId in tagIds })
    }

    companion object {
        private const val FORMAT = "simple-accounting-ledger"
        private const val VERSION = 6

        fun decode(root: JSONObject): Snapshot {
            require(root.getString("format") == FORMAT && root.int("version") in 1..VERSION)
            return Snapshot(
                scenes = if (root.int("version") < 5) emptyList() else root.rows("scenes", 9) {
                    Scene(text(0), long(1), long(2), long(3), bool(4), bool(5), long(6), long(7), long(8))
                },
                settlements = if (root.int("version") < 6) emptyList() else root.rows("settlements", 9) {
                    Settlement(long(0), long(1), text(2), long(3), long(4), long(5), long(6), bool(7), long(8))
                },
                plans = if (root.int("version") < 4) emptyList() else root.rows("plans", 8) {
                    Plan(long(0), text(1), long(2), long(3), long(4), bool(5), long(6), bool(7))
                },
                limits = if (root.int("version") == 1) emptyList() else root.rows("categoryBudgets", 3) {
                    CategoryBudgetEntity(text(0), long(1), long(2))
                },
                entries = root.rows("entries", when (root.int("version")) { in 4..VERSION -> 12; 3 -> 11; else -> 9 }) {
                    EntryEntity(long(0), long(1), int(2), long(3), text(4), long(5), long(6), long(7), bool(8),
                        if (length() >= 11) long(9).takeUnless { it == 0L } else null,
                        if (length() >= 11) int(10).takeUnless { it == 0 } else null,
                        if (length() == 12) long(11) else 0L)
                },
                categories = root.rows("categories", 5) {
                    CategoryEntity(long(0), text(1), int(2), int(3), bool(4))
                },
                budgets = root.rows("budgets", 2) { BudgetEntity(text(0), long(1)) },
                tags = root.rows("tags", 3) { TagEntity(long(0), text(1), bool(2)) },
                links = root.rows("entryTags", 2) { EntryTagCrossRef(long(0), long(1)) },
            )
        }
    }
}

private fun row(vararg values: Any) = JSONArray().apply { values.forEach { put(it) } }

private fun <T> List<T>.rows(encode: T.() -> JSONArray) =
    JSONArray().apply { this@rows.forEach { put(it.encode()) } }

private fun <T> JSONObject.rows(key: String, width: Int, decode: JSONArray.() -> T): List<T> {
    val rows = getJSONArray(key)
    return List(rows.length()) { index ->
        rows.getJSONArray(index).also { require(it.length() == width) }.decode()
    }
}

private fun Any.asLong(): Long {
    require(this is Int || this is Long)
    return (this as Number).toLong()
}

private fun Long.asInt(): Int = toInt().also { require(it.toLong() == this) }
private fun JSONObject.int(key: String): Int = get(key).asLong().asInt()
private fun JSONArray.long(index: Int): Long = get(index).asLong()
private fun JSONArray.int(index: Int): Int = long(index).asInt()
private fun JSONArray.text(index: Int): String = get(index) as String
private fun JSONArray.bool(index: Int): Boolean = get(index) as Boolean
