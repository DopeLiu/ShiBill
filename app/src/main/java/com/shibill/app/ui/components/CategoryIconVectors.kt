package com.shibill.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * material-icons-extended 未提供的分类图标（手工矢量，24×24 视口）。
 * - Tshirt：服饰分类
 * - ToiletPaper：日用分类（替换原 shopping_cart）
 */
object CategoryIconVectors {

    private const val TSHIRT_PATH =
        "M8.8,3.2 L4.7,5.5 L2.2,11.3 L6.3,13.2 L6.3,20.8 L17.7,20.8 L17.7,13.2 " +
            "L21.8,11.3 L19.3,5.5 L15.2,3.2 C14.8,4.9 13.6,6 12,6 C10.4,6 9.2,4.9 8.8,3.2 Z"

    private const val TOILET_PAPER_PATH =
        "M3.6,7 a6.3,3 0 0 1 12.6,0 v8 a6.3,3 0 0 1 -12.6,0 Z " +
            "M14.1,9.6 H18.9 A1.4,1.4 0 0 1 20.3,11 V18.8 A1.4,1.4 0 0 1 18.9,20.2 H14.1 Z " +
            "M12.1,7 C12.1,6.17 11.11,5.5 9.9,5.5 C8.69,5.5 6.7,6.17 6.7,7 " +
            "C6.7,7.83 8.69,8.5 9.9,8.5 C11.11,8.5 12.1,7.83 12.1,7 Z"

    val Tshirt: ImageVector by lazy { build("Tshirt", TSHIRT_PATH) }

    val ToiletPaper: ImageVector by lazy { build("ToiletPaper", TOILET_PAPER_PATH) }

    private fun build(name: String, path: String): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(
            pathData = PathParser().parsePathString(path).toNodes(),
            fill = SolidColor(Color.Black)
        ).build()
}
