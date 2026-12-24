package com.shibill.app.ui.confirm

import com.shibill.app.data.db.CategoryEntity
import com.shibill.app.parse.Classifier

/**
 * 确认页分类九宫格的行划分规则：
 * - 每行 4 列；
 * - 「未分类」占用 2 列（避免末尾只剩一个半宽空格）；
 * - 该行剩余宽度不足以放下当前项时换行。
 */
object CategoryGridLayout {

    const val COLUMNS = 4
    const val UNCATEGORIZED_SPAN = 2

    fun spanOf(category: CategoryEntity): Int =
        if (category.name == Classifier.UNCATEGORIZED_NAME) UNCATEGORIZED_SPAN else 1

    fun rowsOf(categories: List<CategoryEntity>): List<List<CategoryEntity>> {
        val rows = mutableListOf<MutableList<CategoryEntity>>()
        for (category in categories) {
            val span = spanOf(category)
            val last = rows.lastOrNull()
            if (last == null || last.size + span > COLUMNS) {
                rows.add(mutableListOf(category))
            } else {
                last.add(category)
            }
        }
        return rows
    }
}
