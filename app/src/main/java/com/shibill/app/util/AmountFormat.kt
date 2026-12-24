package com.shibill.app.util

import java.util.Locale
import kotlin.math.abs

object AmountFormat {

    /** "¥25.00" */
    fun format(amount: Double): String = "¥" + String.format(Locale.ROOT, "%.2f", abs(amount))

    /** 带方向符号："-¥25.00"（支出） / "+¥25.00"（收入） */
    fun formatSigned(amount: Double, isIncome: Boolean): String =
        (if (isIncome) "+" else "-") + format(amount)

    /** 结余等可为负的金额："¥25.00" / "-¥25.00"；四舍五入后为 0 时不显示负号 */
    fun formatBalance(balance: Double): String {
        val absText = String.format(Locale.ROOT, "%.2f", abs(balance))
        return if (balance < 0.0 && absText != "0.00") "-¥$absText" else "¥$absText"
    }

    /** 解析用户输入 / 账单文本："1,234.50" → 1234.5；非法或负数返回 null */
    fun parse(text: String): Double? =
        text.replace(",", "").trim().toDoubleOrNull()?.takeIf { it >= 0 }
}
