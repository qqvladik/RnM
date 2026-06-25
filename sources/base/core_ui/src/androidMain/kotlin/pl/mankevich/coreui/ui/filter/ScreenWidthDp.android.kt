package pl.mankevich.coreui.ui.filter

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration

@Composable
actual fun screenWidthDp(): Int = LocalConfiguration.current.screenWidthDp
