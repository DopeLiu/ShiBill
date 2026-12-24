package com.shibill.app.parse

import com.shibill.app.parse.model.BillSource
import com.shibill.app.parse.model.BillType
import com.shibill.app.parse.model.RawEvent
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** v0.1.4 新增内置规则「支付宝交易提醒」的解析用例 */
class AlipayTradeReminderRuleTest {

    private val engine = RuleEngine(FakeRuleDao())
    private val fixedTime = 1_760_000_000_000L

    private fun event(text: String) = RawEvent(
        source = BillSource.NOTIFICATION,
        appPackage = "com.eg.android.AlipayGphone",
        rawText = text,
        occurredAt = fixedTime
    )

    @Test
    fun `一笔支出提醒 → 支出`() = runBlocking {
        val bill = engine.parse(event("支付宝交易提醒\n你有一笔12.50元的支出"))
        assertNotNull(bill)
        assertEquals(12.50, bill!!.amount, 0.001)
        assertEquals(BillType.EXPENSE, bill.type)
        assertEquals("支付宝", bill.account)
    }

    @Test
    fun `一笔收入提醒 → 收入`() = runBlocking {
        val bill = engine.parse(event("一笔 8 元的收入"))
        assertNotNull(bill)
        assertEquals(8.0, bill!!.amount, 0.001)
        assertEquals(BillType.INCOME, bill.type)
    }

    @Test
    fun `带货币符号的一笔提醒也可解析`() = runBlocking {
        val bill = engine.parse(event("一笔¥1,234.50元的支出"))
        assertNotNull(bill)
        assertEquals(1234.50, bill!!.amount, 0.001)
    }

    @Test
    fun `缺少收支方向的一笔提醒不匹配`() = runBlocking {
        assertNull(engine.parse(event("你有一笔12.50元的消费")))
    }
}
