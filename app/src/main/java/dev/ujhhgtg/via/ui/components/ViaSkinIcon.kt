package dev.ujhhgtg.via.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.view.View
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.graphics.createBitmap
import dev.ujhhgtg.via.skins.SkinIconKeys
import dev.ujhhgtg.via.skins.SkinResources
import dev.ujhhgtg.via.ui.theme.LocalViaThemeState
import dev.ujhhgtg.via.ui.theme.ViaTheme

/**
 * Loads an icon through [SkinResources] so user-installed PNG skin packs override
 * packaged vector/bitmap drawables seamlessly in Compose.
 */
@Composable
fun rememberSkinPainter(
    @DrawableRes resId: Int,
    iconKey: String? = SkinIconKeys.forDrawable(resId),
): Painter? {
    if (resId == 0 && iconKey == null) return null
    val context = LocalContext.current
    val skinVersion = LocalViaThemeState.current?.skinVersion ?: 0
    val direction = LocalLayoutDirection.current
    val density = LocalDensity.current.density
    // Via also packages rotate and layer-list drawables, which painterResource cannot inflate.
    return remember(context, resId, iconKey, skinVersion, direction, density, ViaTheme.isDark) {
        SkinResources.drawable(context, resId, iconKey)?.mutate()?.let { drawable ->
            drawable.layoutDirection = if (direction == LayoutDirection.Rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            val bitmap = drawableToBitmap(drawable, (24f * density).toInt().coerceAtLeast(1))
            BitmapPainter(bitmap.asImageBitmap())
        }
    }
}

private fun drawableToBitmap(drawable: Drawable, fallbackSize: Int): Bitmap {
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
        return drawable.bitmap
    }
    val width = drawable.intrinsicWidth.takeIf { it > 0 } ?: fallbackSize
    val height = drawable.intrinsicHeight.takeIf { it > 0 } ?: fallbackSize
    val bitmap = createBitmap(width, height)
    val canvas = AndroidCanvas(bitmap)
    drawable.setBounds(0, 0, width, height)
    drawable.draw(canvas)
    return bitmap
}

@Composable
fun ViaSkinIcon(
    @DrawableRes resId: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    iconKey: String? = SkinIconKeys.forDrawable(resId),
    contentScale: ContentScale = ContentScale.Fit,
) {
    val painter = rememberSkinPainter(resId, iconKey) ?: return
    Image(
        painter = painter,
        contentDescription = contentDescription,
        modifier = modifier,
        colorFilter = tint?.let { ColorFilter.tint(it) },
        contentScale = contentScale,
    )
}
