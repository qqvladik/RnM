package pl.mankevich.rnm.presentation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import pl.mankevich.dependencies.DependenciesProvider
import pl.mankevich.dependencies.LocalDependenciesProvider
import pl.mankevich.designsystem.theme.RnmTheme

/**
 * The shared root of the application UI: theme, background surface, the DependenciesProvider
 * composition local and the root NavHost. Lifted verbatim out of `MainActivity.setContent`.
 *
 * Both stacks (legacy Dagger and kmp kotlin-inject) render this same composable; only the
 * construction of [dependenciesProvider] differs between them, which is what makes the A/B
 * meaningful.
 *
 * [navController] is hoisted as a defaulted parameter so a platform launcher can hold on to the
 * reference it needs — Android uses it for deep-link handling in `onNewIntent`.
 */
@Composable
fun App(
    dependenciesProvider: DependenciesProvider,
    navController: NavHostController = rememberNavController(),
) {
    RnmTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            CompositionLocalProvider(
                LocalDependenciesProvider provides dependenciesProvider
            ) {
                Navigation(navController)
            }
        }
    }
}
