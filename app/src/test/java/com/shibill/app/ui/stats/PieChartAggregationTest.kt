package com.shibill.app.ui.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class PieChartAggregationTest {

    private fun displayFractions(model: PieChartModel, original: List<Float>): List<Float> =
        model.groups.map { g -> g.sourceIndices.sumOf { original[it].toDouble() }.toFloat() }

    private fun assertInvariants(original: List<Float>, model: PieChartModel) {
        val display = displayFractions(model, original)
        val sides = PieLabelLayout.sidesOf(display, model.rotationDeg)
        val right = sides.count { it == PieLabelSide.RIGHT }
        val left = sides.count { it == PieLabelSide.LEFT }
        assertTrue("右侧标签数应 ≤ 3，实际 $right", right <= PieChartAggregation.MAX_RIGHT)
        assertTrue("左侧标签数应 ≤ 4，实际 $left", left <= PieChartAggregation.MAX_LEFT)
        assertEquals(original.indices.toList(), model.groups.flatMap { it.sourceIndices }.sorted())
        model.groups.forEachIndexed { index, group ->
            if (group.isOther) assertEquals(model.groups.lastIndex, index)
        }
        val specificCount = model.groups.count { !it.isOther }
        assertTrue("具体分类数应 ≤ 6，实际 $specificCount", specificCount <= PieChartAggregation.MAX_SPECIFIC)
    }

    @Test
    fun `不超过6个分类时不生成其他`() {
        val original = listOf(0.35f, 0.25f, 0.15f, 0.15f, 0.10f)
        val model = PieChartAggregation.build(original)
        assertEquals(5, model.groups.size)
        assertTrue(model.groups.none { it.isOther })
        assertEquals(0f, model.rotationDeg, 0.02f)
        assertInvariants(original, model)
    }

    @Test
    fun `7个分类时第7个并入其他`() {
        val original = listOf(0.20f, 0.15f, 0.15f, 0.15f, 0.15f, 0.10f, 0.10f)
        val model = PieChartAggregation.build(original)
        assertEquals(7, model.groups.size)
        val other = model.groups.last()
        assertTrue(other.isOther)
        assertEquals(listOf(6), other.sourceIndices)
        val sides = PieLabelLayout.sidesOf(displayFractions(model, original), model.rotationDeg)
        assertEquals(3, sides.count { it == PieLabelSide.RIGHT })
        assertEquals(4, sides.count { it == PieLabelSide.LEFT })
        assertEquals(PieLabelSide.LEFT, sides.last())
        assertInvariants(original, model)
    }

    @Test
    fun `超过6个分类时仅保留前6个与一个其他`() {
        val original = List(10) { 0.1f }
        val model = PieChartAggregation.build(original)
        assertEquals(7, model.groups.size)
        assertEquals((0..5).toList(), model.groups.take(6).flatMap { it.sourceIndices })
        val other = model.groups.last()
        assertTrue(other.isOther)
        assertEquals((6..9).toList(), other.sourceIndices)
        val display = displayFractions(model, original)
        assertEquals(0.4f, display.last(), 0.0001f)
        val sides = PieLabelLayout.sidesOf(display, model.rotationDeg)
        assertEquals(3, sides.count { it == PieLabelSide.RIGHT })
        assertEquals(4, sides.count { it == PieLabelSide.LEFT })
        assertEquals(PieLabelSide.LEFT, sides.last())
        assertInvariants(original, model)
    }

    @Test
    fun `多种偏斜分布下均满足左右数量上限`() {
        val cases = listOf(
            listOf(0.15f, 0.12f, 0.12f, 0.10f, 0.10f, 0.10f, 0.08f, 0.07f, 0.06f, 0.05f, 0.05f),
            listOf(0.90f, 0.02f, 0.02f, 0.02f, 0.02f, 0.02f),
            listOf(0.40f, 0.10f, 0.10f, 0.10f, 0.10f, 0.10f, 0.10f),
            listOf(0.70f, 0.05f, 0.05f, 0.05f, 0.05f, 0.05f, 0.05f),
            listOf(0.25f, 0.20f, 0.15f, 0.15f, 0.15f, 0.10f)
        )
        cases.forEach { original ->
            val model = PieChartAggregation.build(original)
            assertInvariants(original, model)
        }
    }

    @Test
    fun `空数据返回空模型`() {
        val model = PieChartAggregation.build(emptyList())
        assertTrue(model.groups.isEmpty())
        assertEquals(0f, model.rotationDeg, 0.001f)
    }

    @Test
    fun `非空模型的具体分类保持降序且其他在最后`() {
        val original = listOf(0.30f, 0.20f, 0.15f, 0.10f, 0.08f, 0.06f, 0.04f, 0.04f, 0.03f)
        val model = PieChartAggregation.build(original)
        val specific = model.groups.filter { !it.isOther }
        assertEquals(specific.flatMap { it.sourceIndices }, specific.flatMap { it.sourceIndices }.sorted())
        assertTrue(model.groups.last().isOther)
        assertFalse(abs(model.rotationDeg) > 360f)
        assertInvariants(original, model)
    }
}
