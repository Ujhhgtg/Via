package dev.ujhhgtg.via.ui.screens.browser

import android.app.Activity
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.ui.dialog.ViaDialog
import dev.ujhhgtg.via.ui.theme.ViaTheme

internal fun showFreeCopyDialog(activity: Activity, text: String, onCopy: (String) -> Unit) {
    val state = TextFieldState(text, TextRange.Zero)
    ViaDialog(activity)
        .title(R.string.select_text)
        .customContent {
            BasicTextField(
                state = state,
                readOnly = true,
                textStyle = ViaTheme.typography.dialogBody.copy(color = ViaTheme.colors.primaryText),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .heightIn(min = 60.dp, max = (LocalConfiguration.current.screenHeightDp * 4 / 7).dp),
            )
        }
        .positive(android.R.string.copy) { _, _ ->
            val selection = state.selection
            onCopy(if (selection.collapsed) text else text.substring(selection.min, selection.max))
        }
        .negative(android.R.string.cancel)
        .show()
}
