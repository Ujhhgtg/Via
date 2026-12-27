package dev.ujhhgtg.via.downloads

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import dev.ujhhgtg.via.ui.ViaToast
import dev.ujhhgtg.via.ui.theme.ViaTheme
import dev.ujhhgtg.via.ui.theme.viaColors
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.ui.dialog.ViaDialog

/** mark.via.download.p1/r1/w1: Via's application grid and built-in PDF preview entry. */
internal object DownloadOpenWith {
    private data class Option(val title: CharSequence, val icon: Drawable?, val open: () -> Unit)

    fun show(activity: Activity, record: DownloadRecord, detectedApk: Boolean = false, previewPdf: () -> Unit) {
        if (!DownloadFiles.exists(activity, record)) { ViaToast.makeText(activity, R.string.file_does_not_exist, ViaToast.LENGTH_SHORT).show(); return }
        val uri = DownloadFiles.uri(activity, record) ?: return
        val mime = if (detectedApk) "application/vnd.android.package-archive" else DownloadFiles.resolvedMime(record).takeIf { it != "application/octet-stream" }
            ?: activity.contentResolver.getType(uri)?.takeIf { it != "application/octet-stream" }
            ?: DownloadFiles.resolvedMime(record)
        fun dp(value: Int) = (activity.resources.displayMetrics.density * value + .5f).toInt()
        val options = mutableListOf<Option>()
        if (mime == "application/pdf") {
            val icon = ContextCompat.getDrawable(activity, R.drawable.document)?.mutate()?.apply { setTint(activity.viaColors().primaryText.toArgb()) }
            options += Option(activity.getString(R.string.open_option_pdf_preview), icon?.let { InsetDrawable(it, dp(4)) }, previewPdf)
        }
        val intent = Intent(if (mime == "application/vnd.android.package-archive") Intent.ACTION_INSTALL_PACKAGE else Intent.ACTION_VIEW)
            .setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val manager = activity.packageManager
        @Suppress("DEPRECATION")
        val matches = manager.queryIntentActivities(intent, 0).sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.loadLabel(manager).toString() })
        matches.forEach { match ->
            val info = match.activityInfo ?: return@forEach
            val explicit = Intent(intent).setComponent(ComponentName(info.packageName, info.name))
            options += Option(match.loadLabel(manager), match.loadIcon(manager)) {
                runCatching { activity.startActivity(explicit) }.onFailure { ViaToast.makeText(activity, R.string.open_file_failed, ViaToast.LENGTH_SHORT).show() }
            }
        }
        val dialog = ViaDialog(activity).title(R.string.open_with).negative(android.R.string.cancel)
        if (options.isEmpty()) {
            dialog.message(R.string.open_file_no_available_options)
        } else {
            dialog.customContent {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(95.dp),
                    modifier = Modifier.padding(horizontal = 8.dp).heightIn(max = 360.dp),
                ) {
                    items(options) { option ->
                        Column(
                            modifier = Modifier.padding(4.dp).clickable {
                                dialog.dismiss()
                                option.open()
                            }.padding(top = 12.dp, bottom = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            option.icon?.let { icon ->
                                val image = remember(icon) { icon.toBitmap(dp(32), dp(32)).asImageBitmap() }
                                Image(image, null, Modifier.size(32.dp))
                            }
                            BasicText(
                                option.title.toString(),
                                modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp),
                                style = ViaTheme.typography.rowTitle.copy(
                                    fontSize = 11.sp, lineHeight = 15.sp, textAlign = TextAlign.Center,
                                    color = ViaTheme.colors.primaryText,
                                ),
                                minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
        dialog.show()
    }
}
