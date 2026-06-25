package pl.mankevich.coreui.ui.filter

import androidx.compose.runtime.Composable

// containerSize is not in the common WindowInfo interface in CMP 1.7.3 (only skikoMain/androidMain);
// implemented via expect/actual in androidMain, desktopMain, and iosMain.
// See TECH-DEBT #11.
@Composable
expect fun screenWidthDp(): Int
