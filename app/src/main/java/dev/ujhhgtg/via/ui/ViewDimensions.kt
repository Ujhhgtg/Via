package dev.ujhhgtg.via.ui

import android.content.Context

internal fun Context.dp(value: Float): Int =
    (value * resources.displayMetrics.density + 0.5f).toInt()
