package com.shibill.app.ui.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class PieLabelLayoutTest {

    private val width = 312f
    private val ringDiameter = 132f
    private val ringRadius = ringDiameter / 2f
    private val labelHeight = 16f
    private val labelGap = 10f
    private val minSpacing = 4f
    private val verticalPadding = 6f
    private val leaderOut = 6f

    private fun requiredHeight(fractions: List<Float>): Float =
        PieLabelLayout.requiredHeight(fractions, ringDiameter, labelHeight, minSpacing, verticalPadding)

    private fun place(fractions: List<Float>, height: Float = requiredHeight(fractions)): List<PieLabelPlacement> =
        PieLabelLayout.place(
            fractions = fractions,
            width = width,
            height = height,
            ringRadius = ringRadius,
            labelHeight = labelHeight,
            labelGap = labelGap,
            minSpacing = minSpacing,
            verticalPadding = verticalPadding,
            leaderOut = leaderOut
        )

    @Test
    fun `单扇区标签放在右侧中线`() {
        val placements = place(listOf(1f))
        assertEquals(1, placements.size)
        val p = placements.single()
        assertEquals(PieLabelSide.RIGHT, p.side)
        assertEquals(width / 2f + ringRadius, p.anchorX, 0.01f)
        assertEquals(requiredHeight(listOf(1f)) / 2f, p.labelCenterY, 0.01f)
        assertEquals(width / 2f + ringRadius + labelGap, p.labelEdgeX, 0.01f)
    }

    @Test
    fun `按扇区角度分到左右两列`() {
        // 起始 -90° 顺时针：35% 中点 -27°（右）、25% 中点 81°（右）、
        // 15% 中点 153°（左）、15% 中点 207°（左）、10% 中点 252°（左）
        val placements = place(listOf(0.35f, 0.25f, 0.15f, 0.15f, 0.10f))
        assertEquals(
            listOf(
                PieLabelSide.RIGHT,
                PieLabelSide.RIGHT,
                PieLabelSide.LEFT,
                PieLabelSide.LEFT,
                PieLabelSide.LEFT
            ),
            placements.map { it.side }
        )
    }

    @Test
    fun `左侧标签靠环左缘，右侧标签靠环右缘`() {
        val placements = place(listOf(0.5f, 0.5f))
        val right = placements[0]
        val left = placements[1]
        assertEquals(PieLabelSide.RIGHT, right.side)
        assertEquals(PieLabelSide.LEFT, left.side)
        assertEquals(width / 2f + ringRadius + labelGap, right.labelEdgeX, 0.01f)
        assertEquals(width / 2f - ringRadius - labelGap, left.labelEdgeX, 0.01f)
    }

    @Test
    fun `同侧标签密集时自动避让且保持最小间距`() {
        val fractions = List(9) { 0.02f } + 0.82f
        val height = requiredHeight(fractions)
        val placements = place(fractions, height)
        val rightYs = placements.filter { it.side == PieLabelSide.RIGHT }.map { it.labelCenterY }.sorted()
        assertEquals(9, rightYs.size)
        rightYs.zipWithNext().forEach { (a, b) ->
            assertTrue("相邻标签间距应不小于 labelHeight + minSpacing", b - a >= labelHeight + minSpacing - 0.01f)
        }
        val top = verticalPadding + labelHeight / 2f
        val bottom = height - verticalPadding - labelHeight / 2f
        placements.forEach { p ->
            assertTrue(p.labelCenterY >= top - 0.01f)
            assertTrue(p.labelCenterY <= bottom + 0.01f)
        }
    }

    @Test
    fun `图表高度至少容纳环形图`() {
        assertEquals(ringDiameter + 2f * verticalPadding, requiredHeight(listOf(1f)), 0.01f)
    }

    @Test
    fun `同侧标签较多时图表高度按标签数量增长`() {
        val fractions = List(9) { 0.02f } + 0.82f
        val expected = 9 * labelHeight + 8 * minSpacing + 2f * verticalPadding
        assertEquals(expected, requiredHeight(fractions), 0.01f)
        assertTrue(requiredHeight(fractions) > ringDiameter + 2f * verticalPadding)
    }

    @Test
    fun `空数据返回空布局`() {
        assertTrue(place(emptyList()).isEmpty())
        assertEquals(0, PieLabelLayout.maxLabelsPerSide(emptyList()))
    }

    @Test
    fun `常规五分类按引线夹角选择直线或两段折线`() {
        val fractions = listOf(0.35f, 0.25f, 0.15f, 0.15f, 0.10f)
        val blockHeight = 30f
        val height = PieLabelLayout.requiredHeight(fractions, ringDiameter, blockHeight, 6f, verticalPadding)
        val placements = PieLabelLayout.place(
            fractions = fractions,
            width = width,
            height = height,
            ringRadius = ringRadius,
            labelHeight = blockHeight,
            labelGap = labelGap,
            minSpacing = 6f,
            verticalPadding = verticalPadding,
            leaderOut = leaderOut
        )
        assertEquals(
            listOf(
                PieLeaderStyle.STRAIGHT, // 餐饮：直线与径向夹角约 27°
                PieLeaderStyle.BENT,     // 购物：夹角约 93°，改两段折线（折两次）
                PieLeaderStyle.STRAIGHT, // 交通
                PieLeaderStyle.STRAIGHT, // 日用：夹角约 68°，仍用直线
                PieLeaderStyle.BENT      // 娱乐：夹角约 84°，改两段折线
            ),
            placements.map { it.style }
        )
        val cx = width / 2f
        val cy = height / 2f
        val mids = PieLabelLayout.midAngles(fractions)
        placements.forEachIndexed { i, p ->
            // 直线与折线都从扇区圆心角中点的外缘起笔
            val rad = Math.toRadians(mids[i].toDouble())
            assertEquals(cx + ringRadius * kotlin.math.cos(rad).toFloat(), p.anchorX, 0.01f)
            assertEquals(cy + ringRadius * kotlin.math.sin(rad).toFloat(), p.anchorY, 0.01f)
        }
        placements.filter { it.style == PieLeaderStyle.BENT }.forEach { p ->
            // 第一折：沿半径射出短段
            assertEquals(ringRadius + 6f, hypot(p.bend1X - cx, p.bend1Y - cy), 0.01f)
            // 第二折：水平段延伸到环形图外缘所在竖线（右侧 cx+R，左侧 cx-R），停在标签内缘之前
            assertEquals(p.bend1Y, p.bend2Y, 0.01f)
            val expectedCornerX = if (p.side == PieLabelSide.RIGHT) cx + ringRadius else cx - ringRadius
            assertEquals(expectedCornerX, p.bend2X, 0.01f)
            if (p.side == PieLabelSide.RIGHT) {
                assertTrue(p.bend2X >= p.bend1X)
                assertTrue(p.bend2X < p.labelEdgeX)
            } else {
                assertTrue(p.bend2X <= p.bend1X)
                assertTrue(p.bend2X > p.labelEdgeX)
            }
            // 水平段与斜线段都不穿过环形图
            assertTrue(segmentClear(p.anchorX, p.anchorY, p.bend1X, p.bend1Y, cx, cy))
            assertTrue(segmentClear(p.bend1X, p.bend1Y, p.bend2X, p.bend2Y, cx, cy))
            assertTrue(segmentClear(p.bend2X, p.bend2Y, p.labelEdgeX, p.labelCenterY, cx, cy))
        }
    }

    private fun segmentClear(x1: Float, y1: Float, x2: Float, y2: Float, cx: Float, cy: Float): Boolean {
        val dx = x2 - x1
        val dy = y2 - y1
        val len2 = dx * dx + dy * dy
        val t = if (len2 <= 1e-6f) 0f else (((cx - x1) * dx + (cy - y1) * dy) / len2).coerceIn(0f, 1f)
        return hypot(x1 + t * dx - cx, y1 + t * dy - cy) >= ringRadius - 0.01f
    }

    @Test
    fun `长而浅的引线改折两次、短线保持直线`() {
        // 真机 2026-12 支出数据：购物 30% 引线约 46dp、夹角约 71°；餐饮 23% 约 19dp、约 66°；交通 11% 约 96°
        val original = listOf(0.30f, 0.23f, 0.11f, 0.10f, 0.07f, 0.06f, 0.13f)
        val model = PieChartAggregation.build(original)
        val display = model.groups.map { g -> g.sourceIndices.sumOf { original[it].toDouble() }.toFloat() }
        val height = PieLabelLayout.requiredHeight(display, ringDiameter, 30f, 6f, 8f, model.rotationDeg)
        val placements = PieLabelLayout.place(
            fractions = display,
            width = width,
            height = height,
            ringRadius = ringRadius,
            labelHeight = 30f,
            labelGap = 8f,
            minSpacing = 6f,
            verticalPadding = 8f,
            leaderOut = leaderOut,
            rotationDeg = model.rotationDeg
        )
        assertEquals(PieLeaderStyle.BENT, placements[0].style)     // 购物：长且浅 → 折两次
        assertEquals(PieLeaderStyle.STRAIGHT, placements[1].style) // 餐饮：短直线
        assertEquals(PieLeaderStyle.BENT, placements[2].style)     // 交通：夹角过大 → 折两次
        assertEquals(PieLeaderStyle.STRAIGHT, placements[5].style) // 数码：短直线
    }

    @Test
    fun `密集标签下仍使用两段折线且不穿过环形图`() {
        val fractions = List(9) { 0.02f } + 0.82f
        val placements = place(fractions)
        assertTrue(placements.take(9).all { it.style == PieLeaderStyle.BENT })
        assertEquals(PieLeaderStyle.STRAIGHT, placements.last().style)
        val cx = width / 2f
        val cy = requiredHeight(fractions) / 2f
        placements.filter { it.style == PieLeaderStyle.BENT }.forEach { p ->
            assertTrue(segmentClear(p.anchorX, p.anchorY, p.bend1X, p.bend1Y, cx, cy))
            assertTrue(segmentClear(p.bend1X, p.bend1Y, p.bend2X, p.bend2Y, cx, cy))
            assertTrue(segmentClear(p.bend2X, p.bend2Y, p.labelEdgeX, p.labelCenterY, cx, cy))
        }
    }

    @Test
    fun `旋转角使左右两侧标签数量满足上限`() {
        val original = List(10) { 0.1f }
        val model = PieChartAggregation.build(original)
        val display = model.groups.map { g -> g.sourceIndices.sumOf { original[it].toDouble() }.toFloat() }
        val height = PieLabelLayout.requiredHeight(
            display, ringDiameter, 30f, 6f, verticalPadding, model.rotationDeg
        )
        val placements = PieLabelLayout.place(
            fractions = display,
            width = width,
            height = height,
            ringRadius = ringRadius,
            labelHeight = 30f,
            labelGap = labelGap,
            minSpacing = 6f,
            verticalPadding = verticalPadding,
            leaderOut = leaderOut,
            rotationDeg = model.rotationDeg
        )
        assertEquals(3, placements.count { it.side == PieLabelSide.RIGHT })
        assertEquals(4, placements.count { it.side == PieLabelSide.LEFT })
        assertEquals(PieLabelSide.LEFT, placements.last().side)
    }
}
