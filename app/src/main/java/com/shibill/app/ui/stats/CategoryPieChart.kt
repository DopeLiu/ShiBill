package com.shibill.app.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.shibill.app.ui.components.CategoryIcons
import com.shibill.app.ui.theme.AmountStyle
import com.shibill.app.ui.theme.AppSpacing
import com.shibill.app.ui.theme.categoryColor
import com.shibill.app.util.AmountFormat

/**
 * 分类占比环形图（分类明细页 / 统计页）。
 * 颜色沿用各分类的色族 content 色；中心显示合计，下方为图例。
 *
 * 说明：v0.1.4 原始实现使用带引线标签的画布布局（PieChartLayout），
 * 当前版本以「环形图 + 图例」还原同等信息与无障碍描述。
 */
@Composable
fun CategoryPieChart(
    stats: List<CategoryStat>,
    total: Double,
    modifier: Modifier = Modifier
) {
    if (stats.isEmpty() || total <= 0.0) return

    val slices = stats.map { stat ->
        val color = categoryColor(stat.category?.icon ?: CategoryIcons.FALLBACK).content
        stat to color
    }
    val description = "分类饼图，共 ${stats.size} 项，合计 ${AmountFormat.format(total)}"

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(168.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(168.dp)) {
                val stroke = 22.dp.toPx()
                val inset = stroke / 2f
                val arcSize = Size(size.width - stroke, size.height - stroke)
                val topLeft = Offset(inset, inset)
                val gapDeg = if (slices.size > 1) 2f else 0f
                var start = -90f
                slices.forEach { (stat, color) ->
                    val sweep = stat.fraction * 360f
                    val drawSweep = (sweep - gapDeg).coerceAtLeast(0f)
                    if (drawSweep > 0f) {
                        drawArc(
                            color = color,
                            startAngle = start + gapDeg / 2f,
                            sweepAngle = drawSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Butt)
                        )
                    }
                    start += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "合计",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = AmountFormat.format(total),
                    style = AmountStyle.Row,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Spacer(Modifier.height(AppSpacing.md))
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            slices.chunked(2).forEach { pair ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    pair.forEach { (stat, color) ->
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .padding(0.dp)
                            ) {
                                Canvas(Modifier.size(10.dp)) {
                                    drawCircle(color = color)
                                }
                            }
                            Spacer(Modifier.width(AppSpacing.sm))
                            Text(
                                text = stat.category?.name ?: "未分类",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                                maxLines = 1
                            )
                            Text(
                                text = "${(stat.fraction * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
