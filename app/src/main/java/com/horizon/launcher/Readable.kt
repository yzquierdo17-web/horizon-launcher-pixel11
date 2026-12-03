package com.horizon.launcher

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Full screen on phones; on tablets, a centred column of comfortable reading width instead of
 * lines that stretch across the whole screen.
 */
fun Modifier.readableWidth(): Modifier = this
    .fillMaxSize()
    .wrapContentWidth(Alignment.CenterHorizontally)
    .widthIn(max = 760.dp)
