package com.openbrush.picoviewer.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.systemColorScheme

@Composable
fun ViewerTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    PicoTheme(colorScheme = remember(context) { systemColorScheme(context) }, content = content)
}
