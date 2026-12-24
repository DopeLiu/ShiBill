package com.shibill.app.parse

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentHintTest {

    @Test
    fun `微信支付已支付通知 → 疑似支付`() {
        assertTrue(PaymentHint.looksLikePayment("微信支付\n已支付¥10.00"))
    }

    @Test
    fun `微信支付收款通知 → 疑似支付`() {
        assertTrue(PaymentHint.looksLikePayment("微信支付收款0.01元(朋友到店)"))
    }

    @Test
    fun `支付宝扣款通知 → 疑似支付`() {
        assertTrue(PaymentHint.looksLikePayment("支付宝\n扣款12.5元"))
    }

    @Test
    fun `无品牌词的交易提醒 → 仅凭金额与关键词也判定为疑似支付`() {
        assertTrue(PaymentHint.looksLikePayment("你有一笔3.00元的支出"))
    }

    @Test
    fun `空文本 → 不是支付`() {
        assertFalse(PaymentHint.looksLikePayment(""))
        assertFalse(PaymentHint.looksLikePayment("   "))
    }

    @Test
    fun `没有金额 → 不是支付`() {
        assertFalse(PaymentHint.looksLikePayment("微信支付\n已支付成功"))
        assertFalse(PaymentHint.looksLikePayment("支付宝\n支付服务已升级，请查看"))
    }

    @Test
    fun `只有金额没有支付动作关键词 → 不是支付`() {
        assertFalse(PaymentHint.looksLikePayment("微信支付\n会员余额10.00元"))
    }
}
