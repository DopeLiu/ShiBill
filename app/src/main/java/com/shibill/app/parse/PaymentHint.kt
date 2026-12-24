package com.shibill.app.parse

import com.shibill.app.util.Constants

/**
 * 解析失败时的「疑似支付」判定（§6.1 降噪门槛）。
 *
 * 规则：
 * 1. 文本必须包含金额形态（¥12.34 / 12.34元）——避免把「微信支付已更新」之类的通知当成支付；
 * 2. 先剥离品牌词（微信支付 / 支付宝），剩余文本需包含 Constants.PAYMENT_HINT_KEYWORDS 之一
 *    ——品牌词本身已出现在通知标题里，不能作为「支付动作」的证据。
 */
object PaymentHint {

    private val BRAND_TOKENS = listOf("微信支付", "支付宝")

    private val AMOUNT = Regex("[¥￥]\\s*\\d[\\d,]*(?:\\.\\d{1,2})?|\\d[\\d,]*(?:\\.\\d{1,2})?\\s*元")

    fun looksLikePayment(rawText: String): Boolean {
        if (rawText.isBlank()) return false
        if (!AMOUNT.containsMatchIn(rawText)) return false
        var text = rawText
        for (token in BRAND_TOKENS) {
            text = text.replace(token, " ")
        }
        return Constants.PAYMENT_HINT_KEYWORDS.any { text.contains(it) }
    }
}
