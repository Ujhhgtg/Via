package dev.ujhhgtg.via.settings

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.common.GeneratedDocumentState
import dev.ujhhgtg.via.engine.EnginePage
import dev.ujhhgtg.via.engine.Engines
import dev.ujhhgtg.via.ui.components.ViaSlider
import dev.ujhhgtg.via.ui.theme.ViaTheme
import dev.ujhhgtg.via.ui.dialog.ViaDialog
import java.util.Locale
import kotlin.math.roundToInt

/** Pure Compose browser text zoom popup (menu action 29 / site settings live preview). */
object TextZoomDialogs {
    fun sample(context: Context): String = context.getString(
        if (Locale.getDefault().country.equals("CN", true)) R.string.night_filter_preview_china else R.string.night_filter_preview,
    )

    fun showBrowser(
        activity: Activity,
        currentPage: () -> EnginePage?,
        siteOnly: Boolean = false,
        onChanged: () -> Unit,
        onCancelled: (() -> Unit)? = null,
    ) {
        val repository = TextZoomRepository(activity)
        val url = currentPage()?.url.orEmpty()
        val siteOverride = repository.overrideForUrl(url)
        val global = repository.global
        val forSite = (siteOverride > 0 || siteOnly) && Engines.backend.capabilities.perPageTextZoom
        val initial = if (forSite && siteOverride != 0) siteOverride else global

        ViaDialog(activity)
            .blurMode(2)
            .onCancel { if (siteOnly) onCancelled?.invoke() }
            .customContent {
                var percent by remember { mutableIntStateOf(initial) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    BasicText(
                        text = String.format(Locale.ROOT, "%d%%", percent),
                        style = ViaTheme.typography.toolbarTitle.copy(
                            color = ViaTheme.colors.primaryText,
                            textAlign = TextAlign.Center,
                        ),
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                    ViaSlider(
                        value = ((percent - 50) / 5).toFloat(),
                        onValueChange = { raw ->
                            val next = raw.roundToInt().coerceIn(0, 30) * 5 + 50
                            if (next != percent) {
                                percent = next
                                currentPage()
                                    ?.takeUnless { it.url.orEmpty().startsWith("file://", true) }
                                    ?.setTextZoom(next)
                            }
                        },
                        valueRange = 0f..30f,
                        steps = 29,
                        onValueChangeFinished = {
                            if (forSite) repository.saveForUrl(url, percent) else repository.global = percent
                            GeneratedDocumentState.mark(GeneratedDocumentState.PAGE_SETTINGS)
                            onChanged()
                        },
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    )
                    if (forSite) {
                        BasicText(
                            text = activity.getString(R.string.only_take_effect_for_current_site),
                            style = ViaTheme.typography.rowSummary.copy(
                                color = ViaTheme.colors.secondaryText,
                                textAlign = TextAlign.Center,
                            ),
                            modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
                        )
                    }
                }
            }
            .show()
    }
}
