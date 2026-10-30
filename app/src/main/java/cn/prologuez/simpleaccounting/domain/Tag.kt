package cn.prologuez.simpleaccounting.domain

/** 一笔账目可以带多个标签；标签与分类相互独立。 */
data class Tag(
    val id: Long,
    val name: String,
    val isArchived: Boolean = false,
)

/** 记账表单里可选的标签。 */
data class TagOption(
    val id: Long,
    val name: String,
    val isArchived: Boolean = false,
) {
    val displayName: String get() = if (isArchived) "$name（已删除）" else name
}

/**
 * 可选标签：未归档标签按 id 排序；编辑历史账目时，把已归档但仍被选中的标签附在末尾。
 */
fun tagOptions(
    tags: List<Tag>,
    selectedTagIds: Set<Long> = emptySet(),
): List<TagOption> {
    val active = tags
        .filterNot { it.isArchived }
        .sortedBy { it.id }
        .map { TagOption(id = it.id, name = it.name) }
    val activeIds = active.mapTo(mutableSetOf()) { it.id }
    val archivedSelected = tags
        .filter { it.isArchived && it.id in selectedTagIds && it.id !in activeIds }
        .sortedBy { it.id }
        .map { TagOption(id = it.id, name = it.name, isArchived = true) }
    return active + archivedSelected
}
