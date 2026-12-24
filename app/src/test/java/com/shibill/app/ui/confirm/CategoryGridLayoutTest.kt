package com.shibill.app.ui.confirm

import com.shibill.app.data.db.CategoryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryGridLayoutTest {

    private fun category(name: String) = CategoryEntity(name = name)

    @Test
    fun `未分类占两列，其余占一列`() {
        assertEquals(2, CategoryGridLayout.spanOf(category("未分类")))
        assertEquals(1, CategoryGridLayout.spanOf(category("餐饮")))
    }

    @Test
    fun `四个普通分类排成一行`() {
        val rows = CategoryGridLayout.rowsOf(listOf("餐饮", "购物", "交通", "日用").map(::category))
        assertEquals(1, rows.size)
        assertEquals(4, rows.first().size)
    }

    @Test
    fun `第五个普通分类另起一行`() {
        val rows = CategoryGridLayout.rowsOf(
            listOf("餐饮", "购物", "交通", "日用", "服饰").map(::category)
        )
        assertEquals(listOf(4, 1), rows.map { it.size })
    }

    @Test
    fun `未分类在行尾放不下时另起一行`() {
        val rows = CategoryGridLayout.rowsOf(
            listOf("餐饮", "购物", "交通", "未分类").map(::category)
        )
        assertEquals(2, rows.size)
        assertEquals(listOf("餐饮", "购物", "交通"), rows[0].map { it.name })
        assertEquals(listOf("未分类"), rows[1].map { it.name })
    }

    @Test
    fun `未分类另起一行后，后续分类可与其同行`() {
        val rows = CategoryGridLayout.rowsOf(
            listOf("餐饮", "购物", "交通", "日用", "未分类", "其他支出").map(::category)
        )
        assertEquals(2, rows.size)
        assertEquals(listOf("未分类", "其他支出"), rows[1].map { it.name })
        assertEquals(3, rows[1].sumOf { CategoryGridLayout.spanOf(it) })
    }

    @Test
    fun `前置两列时未分类可以接在同一行`() {
        val rows = CategoryGridLayout.rowsOf(
            listOf("餐饮", "购物", "未分类").map(::category)
        )
        assertEquals(1, rows.size)
        assertEquals(listOf("餐饮", "购物", "未分类"), rows[0].map { it.name })
        assertEquals(4, rows[0].sumOf { CategoryGridLayout.spanOf(it) })
    }

    @Test
    fun `每行总列数不超过 4 且不丢分类`() {
        val categories = listOf(
            "餐饮", "购物", "交通", "日用", "服饰", "通讯", "数码", "居住", "娱乐",
            "医疗", "教育", "礼金", "宠物", "其他支出", "未分类"
        ).map(::category)
        val rows = CategoryGridLayout.rowsOf(categories)
        rows.forEach { row ->
            assertTrue(row.sumOf { CategoryGridLayout.spanOf(it) } <= CategoryGridLayout.COLUMNS)
        }
        assertEquals(categories, rows.flatten())
        assertEquals(listOf(4, 4, 4, 3), rows.map { it.size })
        assertEquals("未分类", rows.last().last().name)
    }
}
