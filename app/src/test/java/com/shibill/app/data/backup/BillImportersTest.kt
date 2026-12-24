package com.shibill.app.data.backup

import com.shibill.app.data.db.BillDao
import com.shibill.app.data.db.BillEntity
import com.shibill.app.data.db.BillWriter
import com.shibill.app.data.db.SeedData
import com.shibill.app.parse.Classifier
import com.shibill.app.parse.FakeCategoryDao
import com.shibill.app.parse.model.BillType
import com.shibill.app.util.TimeUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.time.LocalDateTime
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BillImportersTest {

    private val classifier: Classifier
        get() = Classifier(
            FakeCategoryDao(SeedData.categories.mapIndexed { index, category -> category.copy(id = index + 1L) })
        )

    // ---- 微信 xlsx ----

    @Test
    fun weChatImporter_parsesExcelSerialDates_andKeepsRefundRows() = runBlocking {
        val dao = FakeBillDao()
        val importer = WeChatXlsxImporter(BillWriter(dao), classifier)

        val summary = importer.import(
            ByteArrayInputStream(
                buildXlsx(
                    weChatHeader() to listOf(
                        listOf(
                            "46380.40195601852", "转账", "张三", "转账备注:微信转账",
                            "支出", "0.01", "零钱", "等待对方确认收钱", "T1", "M1", "/"
                        ),
                        listOf(
                            "46374.64710648148", "拼多多平台商户-退款", "拼多多平台商户", "拼多多平台商户",
                            "收入", "151.3", "零钱", "已全额退款", "T2", "", "/"
                        )
                    )
                )
            )
        )

        assertEquals(2, summary.inserted)
        assertEquals(0, summary.duplicates)
        assertEquals(0, summary.skipped)
        assertEquals(2, dao.bills.size)

        val expense = dao.bills.single { it.type == BillType.EXPENSE }
        assertEquals(0.01, expense.amount, 0.0)
        assertEquals("张三", expense.merchant)
        assertEquals("转账；转账备注:微信转账", expense.note)
        assertEquals(
            LocalDateTime.of(2026, 12, 24, 9, 38, 49),
            TimeUtils.toLocalDateTime(expense.occurredAt)
        )

        val refund = dao.bills.single { it.type == BillType.INCOME }
        assertEquals(151.3, refund.amount, 0.0)
        assertEquals("拼多多平台商户", refund.merchant)
        assertEquals(
            LocalDateTime.of(2026, 12, 18, 15, 31, 50),
            TimeUtils.toLocalDateTime(refund.occurredAt)
        )

        // 同一文件再次导入应全部去重
        val again = importer.import(
            ByteArrayInputStream(
                buildXlsx(
                    weChatHeader() to listOf(
                        listOf(
                            "46380.40195601852", "转账", "张三", "转账备注:微信转账",
                            "支出", "0.01", "零钱", "等待对方确认收钱", "T1", "M1", "/"
                        )
                    )
                )
            )
        )
        assertEquals(0, again.inserted)
        assertEquals(1, again.duplicates)
    }

    // ---- 支付宝 CSV ----

    @Test
    fun alipayImporter_parsesGbkCsv_andSkipsNeutralRows() = runBlocking {
        val dao = FakeBillDao()
        val importer = AlipayCsvImporter(BillWriter(dao), classifier)
        val csv = listOf(
            "------------------------------------------------------------------------------------",
            "导出信息：",
            "导出时间：[2026-12-24 10:12:23]",
            "----------------支付宝支付科技有限公司  电子客户回单------------------------",
            "交易时间,交易分类,交易对方,对方账号,商品说明,收/支,金额,收/付款方式,交易状态,交易订单号,商家订单号,备注,",
            "2026-12-20 19:26:29,餐饮美食,淘宝闪购,e50***@alibaba-inc.com,熊家无二外卖订单,支出,31.79,余额宝,交易成功,T1,M1,,",
            "2026-12-01 10:00:00,投资理财,余额宝,a***@bocim.com,余额宝-自动转入,不计收支,244.75,账户余额,交易成功,T2,M2,,",
            "2026-11-26 10:13:55,收入,****4,250***@qq.com,飞傲耳机,收入,250.00,,交易成功,T3,M3,,"
        ).joinToString("\r\n")
        val bytes = csv.toByteArray(Charset.forName("GBK"))

        val summary = importer.import(ByteArrayInputStream(bytes))

        assertEquals(2, summary.inserted)
        assertEquals(0, summary.duplicates)
        assertEquals(1, summary.skipped)
        assertEquals(2, dao.bills.size)

        val expense = dao.bills.single { it.type == BillType.EXPENSE }
        assertEquals(31.79, expense.amount, 0.0)
        assertEquals("淘宝闪购", expense.merchant)
        assertEquals(TimeUtils.parseDateTime("2026-12-20 19:26:29"), expense.occurredAt)

        val income = dao.bills.single { it.type == BillType.INCOME }
        assertEquals(250.0, income.amount, 0.0)
        assertEquals("****4", income.merchant)
    }

    // ---- Excel 序列日期 ----

    @Test
    fun excelSerialDate_coversKnownValuesAndRejectsInvalidInput() {
        assertEquals(
            LocalDateTime.of(2026, 12, 24, 9, 38, 49),
            TimeUtils.parseExcelSerialDateTime(46380.40195601852)?.let { TimeUtils.toLocalDateTime(it) }
        )
        assertEquals(
            LocalDateTime.of(1900, 1, 1, 0, 0, 0),
            TimeUtils.parseExcelSerialDateTime(1.0)?.let { TimeUtils.toLocalDateTime(it) }
        )
        assertEquals(
            LocalDateTime.of(1900, 3, 1, 0, 0, 0),
            TimeUtils.parseExcelSerialDateTime(61.0)?.let { TimeUtils.toLocalDateTime(it) }
        )
        assertNull(TimeUtils.parseExcelSerialDateTime(Double.NaN))
        assertNull(TimeUtils.parseExcelSerialDateTime(-1.0))
        assertNull(TimeUtils.parseExcelSerialDateTime(1e9))
    }

    private fun weChatHeader(): List<String> = listOf(
        "交易时间", "交易类型", "交易对方", "商品", "收/支", "金额(元)",
        "支付方式", "当前状态", "交易单号", "商户单号", "备注"
    )

    /** 生成最小可读 xlsx：sharedStrings + sheet1，数值单元格写 <v>，其余写共享字符串 */
    private fun buildXlsx(content: Pair<List<String>, List<List<String>>>): ByteArray {
        val rows = listOf(content.first) + content.second
        val shared = mutableListOf<String>()
        fun sharedIndex(value: String): Int {
            val existing = shared.indexOf(value)
            if (existing >= 0) return existing
            shared.add(value)
            return shared.size - 1
        }

        fun escape(text: String): String = text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")

        val numeric = Regex("""-?\d+(\.\d+)?""")
        val sheet = StringBuilder()
        sheet.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sheet.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { r, row ->
            sheet.append("""<row r="${r + 1}">""")
            row.forEachIndexed { c, value ->
                val ref = ('A'.code + c).toChar().toString() + (r + 1)
                if (numeric.matches(value)) {
                    sheet.append("""<c r="$ref"><v>$value</v></c>""")
                } else {
                    sheet.append("""<c r="$ref" t="s"><v>${sharedIndex(value)}</v></c>""")
                }
            }
            sheet.append("</row>")
        }
        sheet.append("</sheetData></worksheet>")

        val sharedXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" count="${shared.size}" uniqueCount="${shared.size}">""")
            shared.forEach { append("""<si><t xml:space="preserve">${escape(it)}</t></si>""") }
            append("</sst>")
        }

        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("xl/sharedStrings.xml"))
            zip.write(sharedXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            zip.write(sheet.toString().toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        return out.toByteArray()
    }

    private class FakeBillDao : BillDao {
        val bills = mutableListOf<BillEntity>()

        override fun observeAll(): Flow<List<BillEntity>> = flowOf(bills)

        override suspend fun getById(id: Long): BillEntity? = bills.firstOrNull { it.id == id }

        override suspend fun countByFingerprint(fingerprint: String): Int =
            bills.count { it.fingerprint == fingerprint }

        override suspend fun insert(bill: BillEntity): Long {
            val id = bills.size + 1L
            bills.add(bill.copy(id = id))
            return id
        }

        override suspend fun insertAll(bills: List<BillEntity>): List<Long> =
            bills.map { insert(it) }

        override suspend fun update(bill: BillEntity) {
            val index = bills.indexOfFirst { it.id == bill.id }
            if (index >= 0) bills[index] = bill
        }

        override suspend fun deleteById(id: Long) {
            bills.removeAll { it.id == id }
        }

        override suspend fun getAll(): List<BillEntity> = bills.toList()

        override suspend fun clear() = bills.clear()
    }
}
