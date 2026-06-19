package com.mttakao.resimemo.domain.category

import com.mttakao.resimemo.data.db.entity.CategoryEntity

data class CategoryPickerOption(
    val categoryId: Long,
    val displayLabel: String
)

data class CategoryPickerGroup(
    val majorName: String,
    val options: List<CategoryPickerOption>
)

class CategoryIndex(categories: List<CategoryEntity>) {
    private val byId = categories.associateBy { it.id }

    fun idOf(major: String, middle: String? = null, minor: String? = null): Long? {
        val majorId = findChildId(major, null) ?: return null
        if (middle == null) return majorId
        val middleId = findChildId(middle, majorId) ?: return null
        if (minor == null) return middleId
        return findChildId(minor, middleId)
    }

    fun pathLabel(categoryId: Long?): String {
        if (categoryId == null) return "カテゴリ未設定"
        return pathLabelFromId(categoryId) ?: "カテゴリ未設定"
    }

    /** 選択可能な葉カテゴリのフルパス一覧（AI解析・支出向け） */
    fun allSelectablePathLabels(): List<String> =
        expenseSelectableCategories().mapNotNull { pathLabelFromId(it.id) }

    fun expenseSelectableCategories(): List<CategoryEntity> =
        selectableCategories().filter { !isIncomeCategory(it.id) }

    fun incomeSelectableCategories(): List<CategoryEntity> =
        selectableCategories().filter { isIncomeCategory(it.id) }

    fun isIncomeCategory(categoryId: Long?): Boolean {
        if (categoryId == null) return false
        return majorCategoryName(categoryId) == IncomeCategoryRules.MAJOR
    }

    fun categoriesForExpensePicker(allCategories: List<CategoryEntity>): List<CategoryEntity> {
        val incomeMajorId = allCategories.firstOrNull {
            it.parentId == null && it.name == IncomeCategoryRules.MAJOR
        }?.id
        if (incomeMajorId == null) return allCategories
        val incomeTreeIds = subtreeCategoryIds(incomeMajorId, allCategories)
        return allCategories.filter { it.id !in incomeTreeIds }
    }

    fun categoriesForIncomePicker(allCategories: List<CategoryEntity>): List<CategoryEntity> {
        val incomeMajorId = allCategories.firstOrNull {
            it.parentId == null && it.name == IncomeCategoryRules.MAJOR
        }?.id ?: return emptyList()
        val incomeTreeIds = subtreeCategoryIds(incomeMajorId, allCategories)
        return allCategories.filter { it.id in incomeTreeIds }
    }

    fun subtreeCategoryIds(rootId: Long): Set<Long> =
        subtreeCategoryIds(rootId, byId.values.toList())

    private fun subtreeCategoryIds(rootId: Long, allCategories: List<CategoryEntity>): Set<Long> {
        val childrenByParent = allCategories.groupBy { it.parentId }
        val ids = mutableSetOf(rootId)
        val queue = ArrayDeque<Long>()
        queue.add(rootId)
        while (queue.isNotEmpty()) {
            val parentId = queue.removeFirst()
            childrenByParent[parentId].orEmpty().forEach { child ->
                if (ids.add(child.id)) {
                    queue.add(child.id)
                }
            }
        }
        return ids
    }

    /** "食費 > 食材 > 野菜" 形式のパスから categoryId を解決する */
    fun resolveCategoryIdFromPath(path: String): Long? {
        val parts = path.split(">").map { it.trim() }.filter { it.isNotEmpty() }
        return when (parts.size) {
            0 -> null
            1 -> idOf(parts[0])
            2 -> idOf(parts[0], parts[1])
            else -> idOf(parts[0], parts[1], parts[2])
        }
    }

    private fun pathLabelFromId(categoryId: Long): String? {
        val names = mutableListOf<String>()
        var current: CategoryEntity? = byId[categoryId] ?: return null
        while (current != null) {
            names.add(0, current.name)
            current = current.parentId?.let { byId[it] }
        }
        return names.joinToString(" > ")
    }

    fun selectableCategories(): List<CategoryEntity> {
        val idsWithChildren = categories.mapNotNull { it.parentId }.toSet()
        return categories
            .filter { it.id !in idsWithChildren }
            .sortedWith(
                compareBy<CategoryEntity>(
                    { majorRankOf(it.id) },
                    { depth(it.id) },
                    { it.sortOrder },
                    { it.id }
                )
            )
    }

    /** 大項目一覧（標準順） */
    fun orderedMajorCategories(): List<CategoryEntity> =
        CategoryDisplayOrder.sortMajors(categories.filter { it.parentId == null })

    /** 指定親の直下子カテゴリ（標準順） */
    fun orderedChildren(parentId: Long): List<CategoryEntity> =
        CategoryDisplayOrder.sortChildren(categories.filter { it.parentId == parentId })

    fun hasChildCategories(categoryId: Long): Boolean =
        categories.any { it.parentId == categoryId }

    /** 検索用: フルパス一致（大項目順） */
    fun searchPickerOptions(query: String): List<CategoryPickerOption> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        return fullPathPickerOptions().filter { it.displayLabel.contains(q, ignoreCase = true) }
    }

    /** ダイアログ用: 大項目 > 中項目 > 小項目 のうち、大項目を除いた表示ラベル */
    fun pickerDisplayLabel(categoryId: Long): String {
        val path = pathNames(categoryId) ?: return ""
        return when {
            path.size >= 3 && path[path.size - 2] == path.last() -> path.last()
            path.size >= 2 -> path.drop(1).joinToString(" > ")
            path.size == 1 -> path[0]
            else -> ""
        }
    }

    /** ダイアログ用: フルパス表示の選択肢一覧（大項目順） */
    fun fullPathPickerOptions(): List<CategoryPickerOption> {
        val selectable = selectableCategories()
        val groupedByMajorId = selectable.groupBy { majorIdOf(it.id) }
        return orderedMajorCategories()
            .flatMap { major ->
                groupedByMajorId[major.id]
                    .orEmpty()
                    .sortedWith(CategoryDisplayOrder::compareChildren)
                    .map { leaf ->
                        CategoryPickerOption(
                            categoryId = leaf.id,
                            displayLabel = pathLabel(leaf.id)
                        )
                    }
            }
    }

    /** ダイアログ用: 大項目ごとにグループ化した選択肢一覧 */
    fun groupedPickerOptions(): List<CategoryPickerGroup> {
        val selectable = selectableCategories()
        val groupedByMajorId = selectable.groupBy { majorIdOf(it.id) }

        return orderedMajorCategories()
            .mapNotNull { major ->
                val options = groupedByMajorId[major.id]
                    ?.sortedWith(CategoryDisplayOrder::compareChildren)
                    ?.map { leaf ->
                        CategoryPickerOption(
                            categoryId = leaf.id,
                            displayLabel = pathLabel(leaf.id)
                        )
                    }
                    .orEmpty()
                if (options.isEmpty()) {
                    null
                } else {
                    CategoryPickerGroup(majorName = major.name, options = options)
                }
            }
    }

    private fun pathNames(categoryId: Long): List<String>? {
        val names = mutableListOf<String>()
        var current: CategoryEntity? = byId[categoryId] ?: return null
        while (current != null) {
            names.add(0, current.name)
            current = current.parentId?.let { byId[it] }
        }
        return names
    }

    private fun majorIdOf(categoryId: Long): Long? {
        var current = byId[categoryId] ?: return null
        while (current.parentId != null) {
            current = byId[current.parentId] ?: return null
        }
        return current.id
    }

    private fun majorRankOf(categoryId: Long): Int {
        val majorId = majorIdOf(categoryId) ?: return Int.MAX_VALUE
        val name = byId[majorId]?.name ?: return Int.MAX_VALUE
        return CategoryDisplayOrder.majorRank(name)
    }

    /** 大項目名を返す。未設定・不明は [UNCategorizedMajor] */
    fun majorCategoryName(categoryId: Long?): String {
        if (categoryId == null) return UNCategorizedMajor
        val majorId = majorIdOf(categoryId) ?: return UNCategorizedMajor
        return byId[majorId]?.name ?: UNCategorizedMajor
    }

    /** 中項目名を返す。未設定・不明は [UNCategorizedMajor] */
    fun middleCategoryName(categoryId: Long?): String {
        if (categoryId == null) return UNCategorizedMajor
        val path = pathNames(categoryId) ?: return UNCategorizedMajor
        return when {
            path.size >= 2 -> path[1]
            else -> UNCategorizedMajor
        }
    }

    /** 小項目名を返す。未設定・不明は [UNCategorizedMajor] */
    fun smallCategoryName(categoryId: Long?): String {
        if (categoryId == null) return UNCategorizedMajor
        val path = pathNames(categoryId) ?: return UNCategorizedMajor
        return when {
            path.size >= 3 -> path[2]
            path.size == 2 -> path[1]
            else -> UNCategorizedMajor
        }
    }

    companion object {
        const val UNCategorizedMajor = "未分類"
    }

    private val categories: List<CategoryEntity> = byId.values.toList()

    private fun findChildId(name: String, parentId: Long?): Long? =
        categories.firstOrNull { it.name == name && it.parentId == parentId }?.id

    private fun depth(categoryId: Long): Int {
        var depth = 0
        var current = byId[categoryId]
        while (current?.parentId != null) {
            depth += 1
            current = byId[current.parentId]
        }
        return depth
    }
}
