package dev.ujhhgtg.via.ui.screens

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.Shell
import dev.ujhhgtg.via.ui.components.ViaPrimaryButton
import dev.ujhhgtg.via.ui.components.ViaSystemBarIcons
import dev.ujhhgtg.via.ui.components.ViaText
import dev.ujhhgtg.via.ui.components.findActivity
import dev.ujhhgtg.via.ui.theme.ViaDimensions
import dev.ujhhgtg.via.ui.theme.ViaTheme
import kotlin.system.exitProcess

const val CODE_MISSING_WEBVIEW = 1
private const val WEBVIEW_PACKAGE = "com.google.android.webview"

@Composable
fun WebViewMissingScreen(code: Int) {
    val context = LocalContext.current
    val country = LocalConfiguration.current.locales[0].country
    val resources = LocalResources.current
    val colors = ViaTheme.colors
    ViaSystemBarIcons(lightStatus = !ViaTheme.isDark)

    val crashedApp = code != CODE_MISSING_WEBVIEW
    val titleSize = 22.sp
    val bodySize = 16.sp

    fun openWebViewStore() {
        val activity = context.findActivity() ?: return
        val market = Intent(Intent.ACTION_VIEW, "market://details?id=$WEBVIEW_PACKAGE".toUri()).apply {
            component = null
            selector = null
        }
        try {
            activity.startActivity(market)
        } catch (_: ActivityNotFoundException) {
            val china = country == "CN"
            val web = (if (china) "http://coolapk.com/apk/" else "https://play.google.com/store/apps/details?id=") + WEBVIEW_PACKAGE
            activity.startActivity(
                Intent.createChooser(
                    Intent(Intent.ACTION_VIEW, web.toUri()),
                    resources.getString(R.string.title_app_chooser),
                ),
            )
        }
    }

    fun restart() {
        context.startActivity(
            Intent.makeRestartActivityTask(ComponentName(context, Shell::class.java))
                .setPackage(context.packageName),
        )
        exitProcess(0)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 32.dp)
                .widthIn(min = 120.dp, max = 300.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            ViaText(
                text = stringResource(R.string.oops),
                fontSize = titleSize,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))
            ViaText(
                text = stringResource(if (crashedApp) R.string.crash_hint else R.string.missing_webview),
                fontSize = bodySize,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(24.dp))
            ViaPrimaryButton(
                text = stringResource(if (crashedApp) R.string.crash_restart else R.string.install),
                fontSize = bodySize,
                contentPadding = PaddingValues(12.dp),
                onClick = { if (crashedApp) restart() else openWebViewStore() },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ViaDimensions.CornerRadius))
                    .clickable {
                        context.findActivity()?.finish()
                        exitProcess(0)
                    }
                    .padding(12.dp),
                contentAlignment = Alignment.Center,
            ) {
                ViaText(
                    text = stringResource(R.string.crash_close),
                    fontSize = bodySize,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
