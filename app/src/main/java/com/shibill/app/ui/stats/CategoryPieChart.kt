package com.shibill.app.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shibill.app.ui.components.CategoryIcons
import com.shibill.app.ui.theme.AmountStyle
import com.shibill.app.ui.theme.categoryColor
import com.shibill.app.util.AmountFormat
import kotlin.math.roundToInt

private val RingDiameter = 124.dp
private val RingStroke = 18.dp

/** 环外缘到标签列（引线终点）的水平间距 */
private val LabelGap = 8.dp

/** 引线终点到标签文字的间距 */
private val LabelTextInset = 3.dp
private val LabelMinSpacing = 6.dp

/** 标签两行（名称+占比 / 金额）之间的行距 */
private val LabelLineGap = 1.dp

/** 上下留白需大于 LeaderOut，避免折线拐点在画布边缘被裁切 */
private val ChartVerticalPadding = 8.dp
private val LeaderOut = 6.dp

/** 两段折线中从扇区沿半径射出的短段长度 */
private val BendOut = 6.dp
private val LeaderStroke = 1.25.dp

private data class PieSlice(
    val label: String,
    val amount: Double,
    val percent: Int,
    val fraction: Float,
    val color: Color
)

/**
 * 分类占比环形图（统计页 / 分类明细页共用）。
 * - 颜色沿用各分类色族的 content 色；「其他」使用灰色族；
 * - 中心显示合计，分类标签通过引线标注在对应扇区两侧：第一行为「分类名 + 占比」，第二行为该项金额；
 * - 引线优先使用直线，仅当直线必然穿过环形图时回退折线；
 * - 最多保留 6 个具体分类，其余合并为「其他」，并保证右侧标签 ≤ 3 个、左侧 ≤ 4 个（含「其他」）。
 */
@Composable
fun CategoryPieChart(
    stats: List<CategoryStat>,
    total: Double,
    modifier: Modifier = Modifier
) {
    if (stats.isEmpty() || total <= 0.0) return

    val sortedStats = remember(stats) { stats.sortedByDescending { it.total } }
    val model = remember(sortedStats, total) {
        PieChartAggregation.build(
            sortedStats.map { stat -> if (total > 0.0) (stat.total / total).toFloat() else 0f }
        )
    }
    val otherColor = categoryColor(CategoryIcons.FALLBACK).content
    val slices = model.groups.map { group ->
        if (group.isOther) {
            val amount = group.sourceIndices.sumOf { sortedStats[it].total }
            PieSlice(
                label = PieChartAggregation.OTHER_LABEL,
                amount = amount,
                percent = if (total > 0.0) ((amount / total) * 100.0).roundToInt() else 0,
                fraction = if (total > 0.0) (amount / total).toFloat() else 0f,
                color = otherColor
            )
        } else {
            val stat = sortedStats[group.sourceIndices.first()]
            val amount = stat.total
            PieSlice(
                label = stat.category?.name ?: "未分类",
                amount = amount,
                percent = if (total > 0.0) ((amount / total) * 100.0).roundToInt() else 0,
                fraction = if (total > 0.0) (amount / total).toFloat() else 0f,
                color = categoryColor(stat.category?.icon ?: CategoryIcons.FALLBACK).content
            )
        }
    }
    val description = buildString {
        append("分类饼图，共 ${stats.size} 项，合计 ${AmountFormat.format(total)}")
        slices.forEach { append("，${it.label} ${it.percent}% ${AmountFormat.format(it.amount)}") }
    }

    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    // 收紧字距，保证「其他收入 100%」这类最长标签在小屏上不被省略
    val labelStyle = MaterialTheme.typography.bodySmall.copy(letterSpacing = 0.2.sp)
    val nameColor = MaterialTheme.colorScheme.onSurface
    val percentColor = MaterialTheme.colorScheme.onSurfaceVariant
    val amountStyle = AmountStyle.Meta.copy(color = percentColor)
    val centerLabelStyle = MaterialTheme.typography.labelSmall.copy(color = percentColor)
    val centerAmountStyle = AmountStyle.Row.copy(color = nameColor)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = description }
    ) {
        val widthPx = constraints.maxWidth.toFloat()
        val outerRadiusPx = with(density) { RingDiameter.toPx() } / 2f
        val labelGapPx = with(density) { LabelGap.toPx() }
        val textInsetPx = with(density) { LabelTextInset.toPx() }
        val minSpacingPx = with(density) { LabelMinSpacing.toPx() }
        val lineGapPx = with(density) { LabelLineGap.toPx() }
        val verticalPaddingPx = with(density) { ChartVerticalPadding.toPx() }
        val leaderOutPx = with(density) { LeaderOut.toPx() }
        val bendOutPx = with(density) { BendOut.toPx() }
        val edgeSafetyPx = with(density) { 1.dp.toPx() }
        val maxLabelWidthPx = (widthPx / 2f - outerRadiusPx - labelGapPx - textInsetPx - edgeSafetyPx)
            .coerceAtLeast(1f).toInt()

        val nameLayouts = remember(slices, maxLabelWidthPx, labelStyle, nameColor, percentColor, density) {
            slices.map { slice ->
                textMeasurer.measure(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = nameColor)) { append(slice.label) }
                        append(" ")
                        withStyle(SpanStyle(color = percentColor)) { append("${slice.percent}%") }
                    },
                    style = labelStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    constraints = Constraints(maxWidth = maxLabelWidthPx)
                )
            }
        }
        val amountLayouts = remember(slices, maxLabelWidthPx, amountStyle, density) {
            slices.map { slice ->
                textMeasurer.measure(
                    text = AmountFormat.format(slice.amount),
                    style = amountStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    constraints = Constraints(maxWidth = maxLabelWidthPx)
                )
            }
        }
        val nameLineHeightPx = nameLayouts.maxOf { it.size.height }.toFloat()
        val amountLineHeightPx = amountLayouts.maxOf { it.size.height }.toFloat()
        val labelBlockHeightPx = nameLineHeightPx + lineGapPx + amountLineHeightPx

        val fractions = slices.map { it.fraction }
        val rotationDeg = model.rotationDeg
        val chartHeightPx = PieLabelLayout.requiredHeight(
            fractions = fractions,
            ringDiameter = outerRadiusPx * 2f,
            labelHeight = labelBlockHeightPx,
            minSpacing = minSpacingPx,
            verticalPadding = verticalPaddingPx,
            rotationDeg = rotationDeg
        )
        val placements = remember(
            fractions, rotationDeg, widthPx, chartHeightPx, outerRadiusPx, labelBlockHeightPx,
            labelGapPx, minSpacingPx, verticalPaddingPx, leaderOutPx, bendOutPx
        ) {
            PieLabelLayout.place(
                fractions = fractions,
                width = widthPx,
                height = chartHeightPx,
                ringRadius = outerRadiusPx,
                labelHeight = labelBlockHeightPx,
                labelGap = labelGapPx,
                minSpacing = minSpacingPx,
                verticalPadding = verticalPaddingPx,
                leaderOut = leaderOutPx,
                rotationDeg = rotationDeg,
                bendOut = bendOutPx
            )
        }

        // 中心金额：内圈宽度不足时按比例缩小字号
        val strokePx = with(density) { RingStroke.toPx() }
        val innerWidthPx = (outerRadiusPx * 2f - 2f * strokePx) * 0.84f
        val totalText = AmountFormat.format(total)
        val totalLayout = remember(totalText, innerWidthPx, centerAmountStyle, density) {
            val base = textMeasurer.measure(
                text = totalText,
                style = centerAmountStyle,
                maxLines = 1,
                softWrap = false
            )
            if (base.size.width <= innerWidthPx) {
                base
            } else {
                val scale = (innerWidthPx / base.size.width).coerceAtLeast(0.5f)
                textMeasurer.measure(
                    text = totalText,
                    style = centerAmountStyle.copy(fontSize = centerAmountStyle.fontSize * scale),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        val centerLabelLayout = remember(centerLabelStyle, density) {
            textMeasurer.measure(
                text = "合计",
                style = centerLabelStyle,
                maxLines = 1,
                softWrap = false
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(with(density) { chartHeightPx.toDp() })
        ) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val arcRadius = outerRadiusPx - strokePx / 2f
            val arcTopLeft = Offset(cx - arcRadius, cy - arcRadius)
            val arcSize = Size(arcRadius * 2f, arcRadius * 2f)

            val gapDeg = if (slices.size > 1) 2f else 0f
            var start = -90f + rotationDeg
            slices.forEach { slice ->
                val sweep = slice.fraction * 360f
                val drawSweep = (sweep - gapDeg).coerceAtLeast(0f)
                if (drawSweep > 0f) {
                    drawArc(
                        color = slice.color,
                        startAngle = start + gapDeg / 2f,
                        sweepAngle = drawSweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                    )
                }
                start += sweep
            }

            val leaderStrokePx = LeaderStroke.toPx()
            placements.forEachIndexed { index, p ->
                val color = slices[index].color
                when (p.style) {
                    PieLeaderStyle.STRAIGHT -> drawLine(
                        color = color,
                        start = Offset(p.anchorX, p.anchorY),
                        end = Offset(p.labelEdgeX, p.labelCenterY),
                        strokeWidth = leaderStrokePx,
                        cap = StrokeCap.Round
                    )
                    PieLeaderStyle.BENT -> {
                        val path = Path().apply {
                            moveTo(p.anchorX, p.anchorY)
                            lineTo(p.bend1X, p.bend1Y)
                            lineTo(p.bend2X, p.bend2Y)
                            lineTo(p.labelEdgeX, p.labelCenterY)
                        }
                        drawPath(
                            path = path,
                            color = color,
                            style = Stroke(width = leaderStrokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                    PieLeaderStyle.ELBOW -> {
                        val path = Path().apply {
                            moveTo(p.anchorX, p.anchorY)
                            lineTo(p.bend1X, p.bend1Y)
                            lineTo(p.labelEdgeX, p.bend1Y)
                            lineTo(p.labelEdgeX, p.labelCenterY)
                        }
                        drawPath(
                            path = path,
                            color = color,
                            style = Stroke(width = leaderStrokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }
            }

            placements.forEachIndexed { index, p ->
                val nameLayout = nameLayouts[index]
                val amountLayout = amountLayouts[index]
                val blockTop = p.labelCenterY - labelBlockHeightPx / 2f
                val nameX = when (p.side) {
                    PieLabelSide.RIGHT -> p.labelEdgeX + textInsetPx
                    PieLabelSide.LEFT -> p.labelEdgeX - textInsetPx - nameLayout.size.width
                }
                val amountX = when (p.side) {
                    PieLabelSide.RIGHT -> p.labelEdgeX + textInsetPx
                    PieLabelSide.LEFT -> p.labelEdgeX - textInsetPx - amountLayout.size.width
                }
                drawText(
                    textLayoutResult = nameLayout,
                    topLeft = Offset(nameX, blockTop)
                )
                drawText(
                    textLayoutResult = amountLayout,
                    topLeft = Offset(amountX, blockTop + nameLineHeightPx + lineGapPx)
                )
            }

            val centerGap = 2.dp.toPx()
            val blockHeight = centerLabelLayout.size.height + centerGap + totalLayout.size.height
            val blockTop = cy - blockHeight / 2f
            drawText(
                textLayoutResult = centerLabelLayout,
                topLeft = Offset(cx - centerLabelLayout.size.width / 2f, blockTop)
            )
            drawText(
                textLayoutResult = totalLayout,
                topLeft = Offset(
                    cx - totalLayout.size.width / 2f,
                    blockTop + centerLabelLayout.size.height + centerGap
                )
            )
        }
    }
}
