package dev.ujhhgtg.via.home

import java.security.MessageDigest
import java.util.Locale

/** i9/a..e packed preferences, transformed exactly as r8/d.l into the renderer's values. */
data class HomeDesign(
    val logoBits: Int = DEFAULT_LOGO_BITS,
    val favoriteBits: Int = DEFAULT_FAVORITE_BITS,
    val searchBits: Int = DEFAULT_SEARCH_BITS,
    val customBits: Int = 0,
    val backgroundBits: Int = 0,
    val accentColor: Int = -1,
    val backgroundPath: String? = null,
    val dark: Boolean = false,
    val backgroundDimmingDisabled: Boolean = false,
    val rtl: Boolean = false,
    val extraCss: String = "",
) {
    val logoWidth get() = logoBits and FIELD_7_MASK
    val logoHeight get() = ((logoBits shr SHIFT_HEIGHT) and FIELD_7_MASK).let { if (it == 0 && logoWidth == 0) 72 else it }
    val logoRadius get() = (maxOf(logoWidth, logoHeight) / 2f * ((logoBits shr SHIFT_RADIUS and FIELD_7_MASK) / 100f)).toInt()
    val logoFontSize get() = logoBits shr SHIFT_EXTRA and LOGO_FONT_SIZE_MASK
    val logoBold get() = logoBits and LOGO_BOLD != 0
    val logoItalic get() = logoBits and LOGO_ITALIC != 0
    val favoriteHeight get() = (favoriteBits shr SHIFT_HEIGHT and FIELD_7_MASK).let {
        if (it == 0) (favoriteBits and FIELD_7_MASK).takeIf { width -> width != 0 } ?: 54 else it
    }
    val favoriteWidth get() = (favoriteBits and FIELD_7_MASK).takeIf { it != 0 } ?: favoriteHeight
    val favoriteRadius get() = (minOf(favoriteWidth, favoriteHeight) / 2f * ((favoriteBits shr SHIFT_RADIUS and FIELD_7_MASK) / 100f)).toInt()
    val favoriteIconDisabled get() = favoriteBits and FAVORITE_ICON_DISABLED != 0
    val favoriteColorDisabled get() = favoriteBits and FAVORITE_COLOR_DISABLED != 0
    val searchLine get() = searchBits and SEARCH_LINE != 0
    val searchAlpha get() = if (searchLine) 0f else (searchBits shr SHIFT_HEIGHT and FIELD_7_MASK) / 100f
    val strokeWidth get() = searchBits shr SHIFT_EXTRA and SEARCH_STROKE_WIDTH_MASK
    val strokeAlpha get() = (searchBits shr SHIFT_RADIUS and FIELD_7_MASK) / 100f
    val searchRadius get() = if (searchLine) 0 else ((searchBits and FIELD_7_MASK) / 100f * (strokeWidth + 23f)).toInt()
    val blur get() = customBits and CUSTOM_BLUR != 0
    val searchEnabled get() = customBits and CUSTOM_HIDE_SEARCH == 0
    val lightForegroundBackground get() = isLightBackground(backgroundBits, accentColor)

    companion object {
        const val DEFAULT_LOGO_BITS = 193766400
        const val DEFAULT_FAVORITE_BITS = 1638446
        const val DEFAULT_SEARCH_BITS = 2490468

        const val SHIFT_WIDTH = 0
        const val SHIFT_HEIGHT = 7
        const val SHIFT_RADIUS = 14
        const val SHIFT_EXTRA = 21

        const val WIDTH_7 = 7
        const val FIELD_7_MASK = (1 shl WIDTH_7) - 1 // 127
        const val LOGO_FONT_SIZE_WIDTH = 6
        const val LOGO_FONT_SIZE_MASK = (1 shl LOGO_FONT_SIZE_WIDTH) - 1 // 63
        const val SEARCH_STROKE_WIDTH_BITS = 3
        const val SEARCH_STROKE_WIDTH_MASK = (1 shl SEARCH_STROKE_WIDTH_BITS) - 1 // 7

        const val LOGO_BOLD = 1 shl 27 // 134217728
        const val LOGO_ITALIC = 1 shl 28 // 268435456
        const val FAVORITE_ICON_DISABLED = 1 shl 21 // 2097152
        const val FAVORITE_COLOR_DISABLED = 1 shl 22 // 4194304
        const val SEARCH_LINE = 1 shl 24 // 16777216
        const val CUSTOM_BLUR = 1 shl 0 // 1
        const val CUSTOM_HIDE_SEARCH = 1 shl 1 // 2

        const val BG_DIM_MASK = FIELD_7_MASK // 0..100 opacity percentage
        const val BG_LIGHT_OVERRIDE = 1 shl 7 // 128
        const val BG_LIGHT_VALUE = 1 shl 8 // 256
        const val BG_DIM_AND_OVERRIDE_MASK = BG_DIM_MASK or BG_LIGHT_OVERRIDE // 255

        fun isLightBackground(backgroundBits: Int, accentColor: Int): Boolean =
            if (backgroundBits and BG_LIGHT_OVERRIDE != 0) backgroundBits and BG_LIGHT_VALUE != 0 else isLight(accentColor)

        fun backgroundDimAlpha(backgroundBits: Int): Int =
            ((backgroundBits and BG_DIM_MASK) / 100f * 255).toInt()
        fun bits(value: Int, shift: Int, width: Int, setting: Int): Int {
            val mask = (1 shl width) - 1
            require(setting in 0..mask)
            return value and (mask shl shift).inv() or (setting shl shift)
        }
        fun bit(value: Int, mask: Int, enabled: Boolean): Int = if (enabled) value or mask else value and mask.inv()
        fun isLight(color: Int) = (color shr 16 and 255) * .299 + (color shr 8 and 255) * .587 + (color and 255) * .114 >= 192
        fun md5(value: String): String = MessageDigest.getInstance("MD5").digest(value.toByteArray(Charsets.UTF_8)).joinToString("") { String.format(Locale.ROOT, "%02x", it.toInt() and 255) }
        fun favoriteColor(url: String): String {
            val hash = md5(url)
            val r = hash.take(3).toInt(16) % 128 + 90
            val g = hash.substring(hash.length / 2 - 3, hash.length / 2).toInt(16) % 128 + 90
            val b = hash.takeLast(3).toInt(16) % 128 + 90
            return "#" + ((r shl 16) or (g shl 8) or b).toString(16)
        }

        /** r8.d.j/m: the homepage color as a paintable argb value. */
        fun favoriteColorInt(url: String): Int {
            val hash = md5(url)
            val r = hash.take(3).toInt(16) % 128 + 90
            val g = hash.substring(hash.length / 2 - 3, hash.length / 2).toInt(16) % 128 + 90
            val b = hash.takeLast(3).toInt(16) % 128 + 90
            return (0xff000000).toInt() or (r shl 16) or (g shl 8) or b
        }
        /** r8.d.h and z8.h0.d both delegate to the same w3.r key as touch/custom icon writes. */
        fun iconName(url: String): String = HomeFavoriteIcons.key(url)
    }
}
