package cn.prologuez.simpleaccounting.domain

/** 分类：账目的归属标签。删除＝归档，历史账目仍能显示原名字。 */
data class Category(
    val id: Long,
    val name: String,
    val type: EntryType,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
)

/** 表单里可选的分类。 */
data class CategoryOption(
    val id: Long,
    val name: String,
    /** 编辑历史账目时，原分类已被删除，仍允许保留并展示。 */
    val isArchived: Boolean = false,
) {
    val displayName: String get() = if (isArchived) "$name（已删除）" else name
}

/** 未选择分类时的兜底分类名（也是首次启动写入的默认分类之一）。 */
const val FALLBACK_CATEGORY_NAME = "其它"

/**
 * 该收支类型当前可选的分类：只列未归档的，按 sortOrder → id 排。
 *
 * [selectedCategoryId] 指向一个已归档分类时（编辑历史账目），把它作为只读附件追加在末尾，
 * 用户仍能看到这条账目原本的分类。
 */
fun categoryOptions(
    categories: List<Category>,
    type: EntryType,
    selectedCategoryId: Long? = null,
): List<CategoryOption> {
    val active = categories.activeOf(type).map { CategoryOption(id = it.id, name = it.name) }
    if (selectedCategoryId == null || active.any { it.id == selectedCategoryId }) return active

    val archived = categories.firstOrNull {
        it.id == selectedCategoryId && it.type == type && it.isArchived
    } ?: return active
    return active + CategoryOption(id = archived.id, name = archived.name, isArchived = true)
}

/** 默认选中哪个分类：上次用过且仍可用 → 兜底的「其它」→ 该类型第一个。 */
fun defaultCategoryId(
    categories: List<Category>,
    type: EntryType,
    lastUsedCategoryId: Long? = null,
): Long? {
    val active = categories.activeOf(type)
    if (lastUsedCategoryId != null && active.any { it.id == lastUsedCategoryId }) {
        return lastUsedCategoryId
    }
    return (active.firstOrNull { it.name == FALLBACK_CATEGORY_NAME } ?: active.firstOrNull())?.id
}

private fun List<Category>.activeOf(type: EntryType): List<Category> =
    filter { !it.isArchived && it.type == type }.sortedWith(compareBy({ it.sortOrder }, { it.id }))
