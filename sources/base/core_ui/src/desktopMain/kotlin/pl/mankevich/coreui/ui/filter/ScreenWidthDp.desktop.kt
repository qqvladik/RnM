package pl.mankevich.coreui.ui.filter

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo

@Composable
actual fun screenWidthDp(): Int {
    val containerWidth = LocalWindowInfo.current.containerSize.width
    return with(LocalDensity.current) { containerWidth.toDp().value.toInt() }
}
