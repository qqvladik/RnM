package pl.mankevich.designsystem

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.runComposeUiTest
import pl.mankevich.designsystem.component.LikeButton
import pl.mankevich.designsystem.theme.RnmTheme
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class DesignSystemResourcesTest {

    // Renders the theme (loads Inter .ttf faces via rnmTypography → rememberInterFontFamily) and a
    // LikeButton (loads ic_heart_filled.xml via the CMP vectorResource default). If any composeResource
    // is missing/misnamed or fails to decode on Desktop, composition throws and the test fails.
    @Test
    fun themeAndIconResourcesComposeOnDesktop() = runComposeUiTest {
        setContent {
            RnmTheme {
                LikeButton(isLiked = true, onLikeChanged = {})
            }
        }
        onNodeWithContentDescription("Favorite").assertExists()
    }
}
