package com.shibill.app.capture

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 通知监听服务在本进程内的实时连接状态。
 * 由 BillNotificationListenerService 的 onListenerConnected / onListenerDisconnected 更新，
 * 供「设置 → 保活设置」与「捕获诊断」页展示。
 *
 * 状态只保存在进程内存中：进程被杀后自动回到未连接，避免展示过期的「已连接」。
 */
object ListenerState {

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    private val _changedAt = MutableStateFlow(0L)
    val changedAt: StateFlow<Long> = _changedAt.asStateFlow()

    fun setConnected(value: Boolean) {
        _connected.value = value
        _changedAt.value = System.currentTimeMillis()
    }
}
