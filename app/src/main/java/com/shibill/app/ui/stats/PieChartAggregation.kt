package com.shibill.app.ui.stats

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** 饼图展示分组：sourceIndices 指向按金额降序排序后的原始分类下标；isOther=true 表示合并后的「其他」。 */
data class PieSliceGroup(
    val sourceIndices: List<Int>,
    val isOther: Boolean
)

/** 饼图展示模型：分组顺序（具体分类在前、「其他」在末尾）与整体旋转角（度，0 表示从 12 点方向开始）。 */
data class PieChartModel(
    val groups: List<PieSliceGroup>,
    val rotationDeg: Float
)

/**
 * 饼图扇区裁剪与左右分侧规则：
 * - 最多保留 6 个具体分类（右侧最多 3 个、左侧最多 3 个），其余统一合并为「其他」放在末尾（左侧）；
 * - 通过最小幅度的整体旋转，使右侧标签数 ≤ 3、左侧标签数（含「其他」）≤ 4；
 * - 若旋转仍无法满足（极端偏斜），继续把末尾分类并入「其他」直到满足。
 * 输入 fractions 需按金额降序排列。
 */
object PieChartAggregation {

    const val MAX_RIGHT = 3
    const val MAX_LEFT = 4
    const val MAX_SPECIFIC = 6
    const val OTHER_LABEL = "其他"
    private const val EPS = 0.01f

    fun build(fractions: List<Float>): PieChartModel {
        val n = fractions.size
        if (n == 0) return PieChartModel(emptyList(), 0f)
        val maxK = min(n, MAX_SPECIFIC)
        for (k in maxK downTo 1) {
            val hasOther = k < n
            val otherFraction = if (hasOther) fractions.subList(k, n).sum() else 0f
            val display = buildList {
                for (i in 0 until k) add(fractions[i])
                if (hasOther) add(otherFraction)
            }
            val mids = PieLabelLayout.midAngles(display, 0f)
            val last = display.lastIndex
            var bestDelta: Float? = null
            val maxM = min(MAX_RIGHT, k)
            for (m in 1..maxM) {
                if (display.size - m > MAX_LEFT) continue
                val lower: Float
                val upper: Float
                if (m < display.size) {
                    lower = max(-90f - mids[0], 90f - mids[m])
                    upper = min(90f - mids[m - 1], 270f - mids[last])
                } else {
                    lower = -90f - mids[0]
                    upper = 90f - mids[last]
                }
                if (lower + EPS >= upper - EPS) continue
                val delta = when {
                    0f < lower + EPS -> lower + EPS
                    0f > upper - EPS -> upper - EPS
                    else -> 0f
                }
                if (bestDelta == null || abs(delta) < abs(bestDelta)) bestDelta = delta
            }
            if (bestDelta != null) {
                val groups = buildList {
                    for (i in 0 until k) add(PieSliceGroup(listOf(i), isOther = false))
                    if (hasOther) add(PieSliceGroup((k until n).toList(), isOther = true))
                }
                return PieChartModel(groups, bestDelta)
            }
        }
        // 理论上不可达（仅 1 个分类时必然可行），兜底全部合并为「其他」
        return PieChartModel(listOf(PieSliceGroup(fractions.indices.toList(), isOther = true)), 0f)
    }
}
