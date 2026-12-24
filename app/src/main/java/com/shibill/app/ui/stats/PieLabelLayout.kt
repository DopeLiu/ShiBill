package com.shibill.app.ui.stats

import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** 标签位于环形图左侧还是右侧。 */
enum class PieLabelSide { LEFT, RIGHT }

/**
 * 引线形态：
 * - STRAIGHT：从扇区中点外缘直接连到标签内缘；
 * - BENT：直线与径向夹角过大（会与环形图形成尖锐夹角）时使用，折两次：
 *   沿半径射出短段 → 水平段 → 斜线指向标签；
 * - ELBOW：极端情况下前两种都会穿过环形图时回退的三段折线（径向 → 水平 → 垂直）。
 */
enum class PieLeaderStyle { STRAIGHT, BENT, ELBOW }

/**
 * 单个扇区标签的引线几何（坐标单位与调用方一致，通常为 px）。
 * - STRAIGHT：anchor → (labelEdgeX, labelCenterY)；
 * - BENT：anchor → (bend1X, bend1Y) → (bend2X, bend2Y) → (labelEdgeX, labelCenterY)；
 * - ELBOW：anchor → (bend1X, bend1Y) → (labelEdgeX, bend1Y) → (labelEdgeX, labelCenterY)。
 */
data class PieLabelPlacement(
    val side: PieLabelSide,
    val anchorX: Float,
    val anchorY: Float,
    val labelEdgeX: Float,
    val labelCenterY: Float,
    val style: PieLeaderStyle,
    val bend1X: Float = 0f,
    val bend1Y: Float = 0f,
    val bend2X: Float = 0f,
    val bend2Y: Float = 0f
)

/**
 * 饼图标签布局：按扇区圆心角中点把标签分到左右两列，并在同侧做碰撞消解
 * （保持最小间距、不越出上下边界）。纯函数，不依赖 Compose，便于单测。
 */
object PieLabelLayout {

    private const val START_ANGLE = -90f

    /** 直线与径向夹角不超过该值（度）时总是使用直线 */
    private const val SHARP_ANGLE = 60f

    /** 夹角在 (SHARP_ANGLE, 90°] 之间时，只有长度不超过 环半径 × 该比例 的短线才允许用直线，否则改折两次 */
    private const val SHORT_LEADER_RATIO = 0.45f

    private const val CLEAR_MARGIN = 0.5f

    /** 各扇区圆心角中点（度）。起始角 -90°（12 点方向）顺时针累加，可整体旋转 rotationDeg；单扇区取旋转后的右侧中线。 */
    fun midAngles(fractions: List<Float>, rotationDeg: Float = 0f): List<Float> {
        if (fractions.size == 1) return listOf(rotationDeg)
        var start = START_ANGLE + rotationDeg
        return fractions.map { f ->
            val sweep = f.coerceAtLeast(0f) * 360f
            val mid = start + sweep / 2f
            start += sweep
            mid
        }
    }

    fun sidesOf(fractions: List<Float>, rotationDeg: Float = 0f): List<PieLabelSide> =
        midAngles(fractions, rotationDeg).map(::sideOf)

    /** 左右两列中标签数量较多的一侧，决定图表所需的最小高度。 */
    fun maxLabelsPerSide(fractions: List<Float>, rotationDeg: Float = 0f): Int {
        val sides = sidesOf(fractions, rotationDeg)
        return max(sides.count { it == PieLabelSide.LEFT }, sides.count { it == PieLabelSide.RIGHT })
    }

    /** 图表总高度：环形图与标签列二者取高者，再加下上留白。labelHeight 为单个标签块的总高度（两行文字 + 行距）。 */
    fun requiredHeight(
        fractions: List<Float>,
        ringDiameter: Float,
        labelHeight: Float,
        minSpacing: Float,
        verticalPadding: Float,
        rotationDeg: Float = 0f
    ): Float {
        val count = maxLabelsPerSide(fractions, rotationDeg)
        val labelsHeight = if (count == 0) 0f else count * labelHeight + (count - 1) * minSpacing
        return max(ringDiameter, labelsHeight) + 2f * verticalPadding
    }

    fun place(
        fractions: List<Float>,
        width: Float,
        height: Float,
        ringRadius: Float,
        labelHeight: Float,
        labelGap: Float,
        minSpacing: Float,
        verticalPadding: Float,
        leaderOut: Float,
        rotationDeg: Float = 0f,
        bendOut: Float = 6f
    ): List<PieLabelPlacement> {
        if (fractions.isEmpty() || width <= 0f || height <= 0f) return emptyList()

        val cx = width / 2f
        val cy = height / 2f
        val mids = midAngles(fractions, rotationDeg)
        val sides = mids.map(::sideOf)
        val desiredY = mids.map { mid ->
            cy + ringRadius * sin(Math.toRadians(mid.toDouble())).toFloat()
        }

        val top = verticalPadding + labelHeight / 2f
        val bottom = height - verticalPadding - labelHeight / 2f
        val step = labelHeight + minSpacing
        val resolvedY = FloatArray(fractions.size)

        for (side in PieLabelSide.entries) {
            val indices = fractions.indices
                .filter { sides[it] == side }
                .sortedBy { desiredY[it] }
            if (indices.isEmpty()) continue

            // 自上而下推开
            var cursor = top
            indices.forEachIndexed { k, idx ->
                val y = if (k == 0) max(desiredY[idx], top) else max(desiredY[idx], cursor)
                resolvedY[idx] = y
                cursor = y + step
            }
            // 越过下边界则自下而上回推；若空间仍不足（调用方未按 requiredHeight 预留），再自上而下夹紧
            if (resolvedY[indices.last()] > bottom) {
                cursor = bottom
                for (k in indices.indices.reversed()) {
                    val idx = indices[k]
                    val y = if (k == indices.lastIndex) min(resolvedY[idx], bottom) else min(resolvedY[idx], cursor)
                    resolvedY[idx] = y
                    cursor = y - step
                }
                if (resolvedY[indices.first()] < top) {
                    cursor = top
                    for (idx in indices) {
                        val y = max(resolvedY[idx], cursor)
                        resolvedY[idx] = y
                        cursor = y + step
                    }
                }
            }
        }

        return mids.mapIndexed { i, mid ->
            val side = sides[i]
            val labelEdgeX = if (side == PieLabelSide.RIGHT) {
                cx + ringRadius + labelGap
            } else {
                cx - ringRadius - labelGap
            }
            val labelCenterY = resolvedY[i]

            val rad = Math.toRadians(mid.toDouble())
            val ux = cos(rad).toFloat()
            val uy = sin(rad).toFloat()
            val anchorX = cx + ringRadius * ux
            val anchorY = cy + ringRadius * uy
            val dx = labelEdgeX - anchorX
            val dy = labelCenterY - anchorY
            val len = hypot(dx, dy)
            val cosAngle = if (len > 1e-3f) ((dx * ux + dy * uy) / len).coerceIn(-1f, 1f) else 1f
            val angleDeg = Math.toDegrees(acos(cosAngle.toDouble())).toFloat()
            // 夹角小 → 直线；夹角偏大但线段很短 → 仍用直线；夹角大且线段长（贴着环边伸出去）→ 折两次
            val useStraight = angleDeg <= SHARP_ANGLE ||
                (angleDeg <= 90f && len <= ringRadius * SHORT_LEADER_RATIO)

            if (useStraight) {
                PieLabelPlacement(
                    side = side,
                    anchorX = anchorX,
                    anchorY = anchorY,
                    labelEdgeX = labelEdgeX,
                    labelCenterY = labelCenterY,
                    style = PieLeaderStyle.STRAIGHT
                )
            } else {
                // 折两次：沿半径射出短段 → 水平段延伸到环形图外缘所在竖线 → 斜线指向标签
                val stubX = cx + (ringRadius + bendOut) * ux
                val stubY = cy + (ringRadius + bendOut) * uy
                val sign = if (side == PieLabelSide.RIGHT) 1f else -1f
                val ringEdgeX = cx + sign * ringRadius
                val cornerX = if (sign > 0f) max(stubX, ringEdgeX) else min(stubX, ringEdgeX)
                val cornerY = stubY
                val clear =
                    segmentClearsCircle(stubX, stubY, cornerX, cornerY, cx, cy, ringRadius, CLEAR_MARGIN) &&
                        segmentClearsCircle(cornerX, cornerY, labelEdgeX, labelCenterY, cx, cy, ringRadius, CLEAR_MARGIN)
                if (clear) {
                    PieLabelPlacement(
                        side = side,
                        anchorX = anchorX,
                        anchorY = anchorY,
                        labelEdgeX = labelEdgeX,
                        labelCenterY = labelCenterY,
                        style = PieLeaderStyle.BENT,
                        bend1X = stubX,
                        bend1Y = stubY,
                        bend2X = cornerX,
                        bend2Y = cornerY
                    )
                } else {
                    // 极端情况：回退三段折线（径向 → 水平 → 垂直），保证不穿过环形图
                    val elbowX = cx + (ringRadius + leaderOut) * ux
                    val elbowY = cy + (ringRadius + leaderOut) * uy
                    PieLabelPlacement(
                        side = side,
                        anchorX = anchorX,
                        anchorY = anchorY,
                        labelEdgeX = labelEdgeX,
                        labelCenterY = labelCenterY,
                        style = PieLeaderStyle.ELBOW,
                        bend1X = elbowX,
                        bend1Y = elbowY,
                        bend2X = labelEdgeX,
                        bend2Y = elbowY
                    )
                }
            }
        }
    }

    private fun sideOf(midAngle: Float): PieLabelSide =
        if (cos(Math.toRadians(midAngle.toDouble())) >= 0.0) PieLabelSide.RIGHT else PieLabelSide.LEFT

    /** 线段是否完全在圆外（圆心到线段的最短距离 ≥ 半径 + 余量）。 */
    private fun segmentClearsCircle(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        cx: Float,
        cy: Float,
        radius: Float,
        margin: Float
    ): Boolean {
        val dx = x2 - x1
        val dy = y2 - y1
        val len2 = dx * dx + dy * dy
        val t = if (len2 <= 1e-6f) 0f else (((cx - x1) * dx + (cy - y1) * dy) / len2).coerceIn(0f, 1f)
        val px = x1 + t * dx
        val py = y1 + t * dy
        return hypot(px - cx, py - cy) >= radius + margin
    }
}
