package com.shibill.app.ui.diagnostics

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.shibill.app.ShiBillApp
import com.shibill.app.capture.ListenerState
import com.shibill.app.data.db.RawEventEntity
import com.shibill.app.ui.components.EmptyHint
import com.shibill.app.ui.components.RowDivider
import com.shibill.app.ui.components.SectionTitle
import com.shibill.app.ui.theme.AppSpacing
import com.shibill.app.util.TimeUtils

/**
 * 捕获诊断页：展示通知监听服务实时连接状态 + 最近 7 天捕获的原始事件记录。
 * 入口：设置 → 通用 → 捕获诊断。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticsScreen(navController: NavHostController) {
    val context = LocalContext.current
    val container = (context.applicationContext as ShiBillApp).container

    val eventsFlow = remember { container.db.rawEventDao().observeRecent(100) }
    val events by eventsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val connected by ListenerState.connected.collectAsStateWithLifecycle()
    val changedAt by ListenerState.changedAt.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("捕获诊断") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding)
        ) {
            item(key = "listener-status") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppSpacing.screenH, vertical = AppSpacing.sm),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(Modifier.padding(AppSpacing.card)) {
                        Text(
                            text = if (connected) "监听服务：已连接" else "监听服务：未连接",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (connected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.error
                        )
                        if (changedAt > 0L) {
                            Spacer(Modifier.height(AppSpacing.xs))
                            Text(
                                text = "最近状态变化：${TimeUtils.formatDateTime(changedAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(AppSpacing.sm))
                        Text(
                            text = if (connected) {
                                "支付通知到达后会在此留下原始记录；记录仅保存在本机，7 天后自动清理。"
                            } else {
                                "当前监听服务未连接，支付通知不会被捕获。请尝试重新打开拾账，或到「设置 → 保活设置」检查通知使用权、后台运行与自启动权限。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item(key = "records-title") {
                SectionTitle(
                    text = "最近捕获记录（${events.size}）",
                    topPadding = AppSpacing.lg,
                    bottomPadding = AppSpacing.xs
                )
            }
            item(key = "records-note") {
                Text(
                    text = "显示最近 100 条，仅保留 7 天；解析失败 / 重复丢弃同样会留下记录。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(
                        start = AppSpacing.screenH,
                        end = AppSpacing.screenH,
                        bottom = AppSpacing.sm
                    )
                )
            }

            if (events.isEmpty()) {
                item(key = "records-empty") { EmptyHint("暂无捕获记录") }
            } else {
                items(events, key = { it.id }) { event ->
                    RawEventRow(event)
                    RowDivider()
                }
            }
            item(key = "bottom-space") { Spacer(Modifier.height(AppSpacing.xxl)) }
        }
    }
}

@Composable
private fun RawEventRow(event: RawEventEntity) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.screenH, vertical = AppSpacing.md)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = event.appPackage,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = statusLabel(event.parsedOk),
                style = MaterialTheme.typography.labelMedium,
                color = when (event.parsedOk) {
                    RawEventEntity.PARSED_OK -> MaterialTheme.colorScheme.primary
                    RawEventEntity.PARSED_FAILED -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = TimeUtils.formatDateTime(event.createdAt),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(AppSpacing.xs))
        Text(
            text = event.rawText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun statusLabel(parsedOk: Int): String = when (parsedOk) {
    RawEventEntity.PARSED_OK -> "解析成功"
    RawEventEntity.PARSED_FAILED -> "解析失败"
    RawEventEntity.PARSED_DUPLICATE -> "重复丢弃"
    else -> "未知($parsedOk)"
}
