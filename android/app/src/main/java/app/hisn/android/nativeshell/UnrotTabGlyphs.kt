package app.hisn.android.nativeshell

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Unrot's own tab glyphs (design/unrot-premium-2026-11-26-core): solid shapes from its world in
 * place of stock Material icons. The bell jar for Today, a shield, an hourglass for Rules, a tree
 * for Progress, a person for You.
 */
internal object UnrotGlyphs {
    private fun glyph(name: String, path: String): ImageVector =
        ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(pathData = addPathNodes(path), fill = SolidColor(Color.Black))
            .build()

    val today by lazy { glyph("UnrotToday", "M10.6 3.2a1.4 1.4 0 1 1 2.8 0v.5a6 6 0 0 1 4.6 5.8V17H6V9.5a6 6 0 0 1 4.6-5.8zM4.5 18.5h15V21h-15z") }
    val shield by lazy { glyph("UnrotShield", "M12 2.5l7.5 3v5.7c0 4.6-3.1 8.3-7.5 10.3-4.4-2-7.5-5.7-7.5-10.3V5.5z") }
    val rules by lazy { glyph("UnrotRules", "M6 2.5h12v3.2l-4.1 6.3 4.1 6.3v3.2H6v-3.2l4.1-6.3L6 5.7z") }
    val progress by lazy { glyph("UnrotProgress", "M12 2a6.5 6.5 0 0 0-1.3 12.87V22h2.6v-7.13A6.5 6.5 0 0 0 12 2z") }
    val you by lazy { glyph("UnrotYou", "M12 3a4.5 4.5 0 1 0 0 9 4.5 4.5 0 0 0 0-9zM3.5 21.5c0-4.7 3.8-7.5 8.5-7.5s8.5 2.8 8.5 7.5z") }
}
