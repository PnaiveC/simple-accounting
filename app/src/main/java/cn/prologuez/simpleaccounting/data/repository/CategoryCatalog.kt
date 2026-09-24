package cn.prologuez.simpleaccounting.data.repository

import cn.prologuez.simpleaccounting.data.toCategories
import cn.prologuez.simpleaccounting.domain.Category
import cn.prologuez.simpleaccounting.domain.CategoryOption
import cn.prologuez.simpleaccounting.domain.EntryType
import cn.prologuez.simpleaccounting.domain.categoryOptions
import cn.prologuez.simpleaccounting.domain.defaultCategoryId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

/**
 * 分类模块：界面要的分类信息都从这里拿。
 *
 * 「库里一定有默认分类」这件事由它自己保证——每条读取路径都先 [CategoryRepository.ensureSeeded]，
 * 调用方不再需要知道种子这回事（原先 HomeViewModel / EntryFormViewModel / SettingsViewModel 各调一次）。
 * 可选项与默认选中的规则在 `domain/Category.kt`（纯函数，JVM 可测）。
 */
class CategoryCatalog(
    private val categories: CategoryRepository,
    private val lastUsed: LastUsedCategoryStore,
) {

    /** 观察全部分类（含已归档）：首页据此把账目映射成分类名。 */
    fun observeAllIncludingArchived(): Flow<List<Category>> =
        categories.observeAllIncludingArchived()
            .onStart { categories.ensureSeeded() }
            .map { it.toCategories() }

    /** 表单可选项：该类型未归档的分类，外加「当前选中项已被删除」时的只读附件。 */
    suspend fun optionsFor(type: EntryType, selectedCategoryId: Long? = null): List<CategoryOption> =
        categoryOptions(allIncludingArchived(), type, selectedCategoryId)

    /** 新建账目默认选中哪个分类：上次用过 → 兜底的「其它」→ 该类型第一个。 */
    suspend fun defaultCategoryId(type: EntryType): Long? =
        defaultCategoryId(allIncludingArchived(), type, lastUsed.get(type))

    /** 导出 CSV 用：含已归档分类，历史账目不会显示成「未分类」。 */
    suspend fun namesIncludingArchived(): Map<Long, String> =
        allIncludingArchived().associate { it.id to it.name }

    suspend fun add(type: EntryType, name: String): Long = categories.add(type, name)

    suspend fun archive(categoryId: Long) = categories.archive(categoryId)

    /** 保存成功后记住这次用的分类，下次新建默认选中它。 */
    suspend fun rememberSelection(type: EntryType, categoryId: Long) =
        lastUsed.set(type, categoryId)

    private suspend fun allIncludingArchived(): List<Category> {
        categories.ensureSeeded()
        return categories.getAll().toCategories()
    }
}
