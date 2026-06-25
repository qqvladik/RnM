package pl.mankevich.designsystem.utils

import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance

@Composable
fun keyboardAsState(): State<Boolean> {
    val density = LocalDensity.current
    val imeBottom = WindowInsets.ime.getBottom(density)
    return rememberUpdatedState(imeBottom > 0)
}

@Composable
fun <T : Any> rememberSaveableMutableStateListOf(vararg elements: T): SnapshotStateList<T> {
    return rememberSaveable(saver = snapshotStateListSaver()) {
        elements.toList().toMutableStateList()
    }
}

private fun <T : Any> snapshotStateListSaver() = listSaver<SnapshotStateList<T>, T>(
    save = { stateList -> stateList.toList() },
    restore = { it.toMutableStateList() },
)

// containerSize is not in the common WindowInfo interface in CMP 1.7.3 (only skikoMain/androidMain);
// implemented via expect/actual in androidMain and desktopMain.
@Composable
expect fun isLandscape(): Boolean

@Composable
fun ObserveGridStateToClearFocus(
    lazyStaggeredGridState: LazyStaggeredGridState,
) {
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) {
        lazyStaggeredGridState.interactionSource.interactions
            .distinctUntilChanged()
            .filterIsInstance<DragInteraction.Start>()
            .collectLatest {
                focusManager.clearFocus()
            }
    }
}
