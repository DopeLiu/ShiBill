package com.shibill.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        BillEntity::class,
        CategoryEntity::class,
        RuleEntity::class,
        RawEventEntity::class
    ],
    version = 7,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun billDao(): BillDao
    abstract fun categoryDao(): CategoryDao
    abstract fun ruleDao(): RuleDao
    abstract fun rawEventDao(): RawEventDao

    companion object {
        private const val DB_NAME = "shibill.db"

        @Volatile
        private var instance: AppDatabase? = null

        /**
         * V1→V2：预置分类名精简（仅更新数据，不改表结构），已有账单的 category_id 不变。
         * 迁移 SQL 必须固化字面量，不得引用 SeedData（后续版本改动不得影响历史迁移）。
         */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val renames = listOf(
                    "餐饮美食" to "餐饮",
                    "交通出行" to "交通",
                    "日用百货" to "日用",
                    "人情往来" to "礼金",
                    "工资收入" to "工资",
                    "退款收入" to "退款",
                    "理财转账" to "理财"
                )
                renames.forEach { (oldName, newName) ->
                    db.execSQL(
                        "UPDATE categories SET name = ? WHERE name = ?",
                        arrayOf(newName, oldName)
                    )
                }
            }
        }

        /**
         * V2→V3：移除无障碍截屏识别通道。
         * - 历史截屏来源的账单 / 原始事件统一改写为手动来源（BillSource.SCREENSHOT 已删除）
         * - 删除仅服务于截屏来源的内置通配规则（空包名 + 内置）
         * 迁移 SQL 必须固化字面量，不得引用 SeedData。
         */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("UPDATE bills SET source = 'MANUAL' WHERE source = 'SCREENSHOT'")
                db.execSQL("UPDATE raw_events SET source = 'MANUAL' WHERE source = 'SCREENSHOT'")
                db.execSQL("DELETE FROM rules WHERE app_package = '' AND built_in = 1")
            }
        }

        /**
         * V3→V4：放宽 2 条**微信**内置规则（允许「品牌词 → 换行 → 方向词 → 金额」的两行式通知）。
         *
         * 背景：监听服务把 标题+正文+大文本 用换行拼接后再做正则匹配，而微信通知标题恒为「微信支付」、
         * 消费通知正文不带品牌词，故 rawText 形如 "微信支付\n已支付¥10.00"。
         * 旧规则把冒号写死（微信支付[：:]），此处是换行 → 整笔解析失败（只弹"手动补记"、永不入账）。
         *
         * 支付宝两条规则**不在本迁移内**：其冒号本来就是可选的（[：:]?），无需修改。
         *
         * seedIfEmpty 仅在 rules 表为空时写入，所以**已安装的老用户必须靠本迁移才能拿到修复**。
         * 迁移 SQL 必须固化字面量，不得引用 SeedData（后续改动不得影响历史迁移）。
         * 按 built_in + name 定位：用户自建规则的 built_in 为 0（见规则编辑弹窗），不受影响。
         */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                listOf(
                    "微信收款" to
                            "微信支付\\s*(?<direction>收款)\\s*[¥￥]?\\s*(?<amount>[\\d,]+\\.?\\d*)",
                    "微信支付通知" to
                            "微信支付[：:]?\\s*(?:(?<direction>已支付|已付款|成功支付|支付成功|付款成功|已收款|成功收款|收款成功)\\s*)?[¥￥]?\\s*(?<amount>[\\d,]+\\.?\\d*)"
                ).forEach { (name, pattern) ->
                    db.execSQL(
                        "UPDATE rules SET pattern = ? WHERE built_in = 1 AND name = ?",
                        arrayOf(pattern, name)
                    )
                }
            }
        }

        /** V4→V5：调整收入类分类顺序（理财 / 其他收入互换位置）。 */
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("UPDATE categories SET sort_order = 14 WHERE name = '理财'")
                db.execSQL("UPDATE categories SET sort_order = 15 WHERE name = '其他收入'")
            }
        }

        /**
         * V5→V6：新增「服饰」「数码」两个支出分类，并整体后移通讯及之后分类的排序；
         * 同时更换「日用」「娱乐」的分类图标（toilet_paper / sports_esports）。
         */
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "INSERT INTO categories (name, icon, keywords, sort_order, built_in) " +
                        "VALUES ('服饰', 'tshirt', '服饰,服装,衣服,裤,鞋,优衣库,耐克,阿迪', 4, 1)"
                )
                db.execSQL(
                    "INSERT INTO categories (name, icon, keywords, sort_order, built_in) " +
                        "VALUES ('数码', 'camera_alt', '数码,相机,手机,电脑,耳机,平板,键盘,显示器,充电', 6, 1)"
                )
                listOf(
                    5 to "通讯",
                    7 to "居住",
                    8 to "娱乐",
                    9 to "医疗",
                    10 to "教育",
                    11 to "礼金",
                    12 to "宠物",
                    13 to "其他支出",
                    14 to "工资",
                    15 to "退款",
                    16 to "理财",
                    17 to "其他收入",
                    18 to "未分类"
                ).forEach { (order, name) ->
                    db.execSQL(
                        "UPDATE categories SET sort_order = ? WHERE name = ?",
                        arrayOf(order, name)
                    )
                }
                db.execSQL("UPDATE categories SET icon = 'toilet_paper' WHERE name = '日用'")
                db.execSQL("UPDATE categories SET icon = 'sports_esports' WHERE name = '娱乐'")
            }
        }

        /** V6→V7：新增「支付宝交易提醒」内置规则（支付宝「一笔 X 元支出/收入」文案）。 */
        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "INSERT INTO rules (name, app_package, pattern, priority, enabled, built_in) " +
                        "SELECT '支付宝交易提醒', 'com.eg.android.AlipayGphone', " +
                        "'一笔\\s*[¥￥]?\\s*(?<amount>[\\d,]+\\.?\\d*)\\s*元\\s*(?:的)?\\s*(?<direction>支出|收入)', " +
                        "100, 1, 1 WHERE NOT EXISTS " +
                        "(SELECT 1 FROM rules WHERE built_in = 1 AND name = '支付宝交易提醒')"
                )
            }
        }

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(
                        MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4,
                        MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7
                    )
                    .build()
                    .also { instance = it }
            }
    }
}
