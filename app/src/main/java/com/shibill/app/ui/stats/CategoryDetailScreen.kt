package com.shibill.app.ui.stats

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.shibill.app.ShiBillApp
import com.shibill.app.parse.model.BillType
import com.shibill.app.ui.components.CategoryBadge
import com.shibill.app.ui.components.CategoryIcons
import com.shibill.app.ui.components.EmptyHint
import com.shibill.app.ui.theme.AmountStyle
import com.shibill.app.ui.theme.AppSpacing
import com.shibill.app.ui.theme.MotionTokens
import com.shibill.app.util.AmountFormat
import java.time.YearMonth
import kotlin.math.roundToInt

/** 分类明细页：展示指定年月 + 收支类型下的分类饼图与全部分类排行。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryDetailScreen(
    navController: NavHostController,
    year: Int,
    month: Int,
    type: String
) {
    val context = LocalContext.current
    val container = (context.applicationContext as ShiBillApp).container
    val billType = remember(type) {
        runCatching { BillType.valueOf(type) }.getOrDefault(BillType.EXPENSE)
    }
    val yearMonth = remember(year, month) {
        runCatching { YearMonth.of(year, month) }.getOrDefault(YearMonth.now())
    }
    val vm: StatsViewModel = viewModel(key = "statsDetail-$year-$month-$type") {
        StatsViewModel(container.db.billDao(), container.db.categoryDao(), yearMonth, billType)
    }
    val state by vm.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("分类明细") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(bottom = AppSpacing.xxl)
        ) {
            item(key = "header") {
                Text(
                    text = "${state.month.year}年${state.month.monthValue}月 · " +
                        if (state.type == BillType.INCOME) "收入" else "支出",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(
                        horizontal = AppSpacing.screenH,
                        vertical = AppSpacing.sm
                    )
                )
            }

            if (state.categoryStats.isEmpty()) {
                item(key = "empty") { EmptyHint("本月暂无数据") }
            } else {
                item(key = "pie") {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AppSpacing.screenH, vertical = AppSpacing.sm),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        CategoryPieChart(
                            stats = state.categoryStats,
                            total = state.total,
                            modifier = Modifier.padding(AppSpacing.card)
                        )
                    }
                }
                item(key = "all-title") {
                    Text(
                        text = "全部 ${state.categoryStats.size} 项",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(
                            start = AppSpacing.screenH,
                            end = AppSpacing.screenH,
                            top = AppSpacing.lg,
                            bottom = AppSpacing.sm
                        )
                    )
                }
                items(state.categoryStats, key = { it.category?.id ?: -1L }) { stat ->
                    CategoryStatRow(stat, modifier = Modifier.animateItem())
                }
            }
        }
    }
}

@Composable
fun CategoryStatRow(stat: CategoryStat, modifier: Modifier = Modifier) {
    // 动效 M5：进度条从 0 生长到目标比例
    val animatedFraction by animateFloatAsState(
        targetValue = stat.fraction,
        animationSpec = tween(MotionTokens.DurationLong, easing = MotionTokens.EaseStandard),
        label = "fraction"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.screenH, vertical = AppSpacing.md)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryBadge(iconName = stat.category?.icon ?: CategoryIcons.FALLBACK, size = 28.dp)
            Spacer(Modifier.width(AppSpacing.md))
            Text(
                text = stat.category?.name ?: "未分类",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = AmountFormat.format(stat.total),
                style = AmountStyle.Row,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(Modifier.height(AppSpacing.sm))
        Row(verticalAlignment = Alignment.CenterVertically) {
            LinearProgressIndicator(
                progress = { animatedFraction },
                modifier = Modifier.weight(1f).height(6.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round
            )
            Spacer(Modifier.width(AppSpacing.sm))
            Text(
                text = "${(stat.fraction * 100).roundToInt()}%",
                style = AmountStyle.Meta,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(38.dp),
                textAlign = TextAlign.End
            )
        }
    }
}
