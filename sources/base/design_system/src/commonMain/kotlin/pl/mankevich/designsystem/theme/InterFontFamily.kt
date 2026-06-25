package pl.mankevich.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import org.jetbrains.compose.resources.Font
import pl.mankevich.designsystem.resources.Res
import pl.mankevich.designsystem.resources.inter_bold
import pl.mankevich.designsystem.resources.inter_italic
import pl.mankevich.designsystem.resources.inter_light
import pl.mankevich.designsystem.resources.inter_medium
import pl.mankevich.designsystem.resources.inter_regular

@Composable
fun rememberInterFontFamily(): FontFamily = FontFamily(
    Font(Res.font.inter_regular, FontWeight.Normal),
    Font(Res.font.inter_light, FontWeight.Light),
    Font(Res.font.inter_medium, FontWeight.Medium),
    Font(Res.font.inter_bold, FontWeight.Bold),
    Font(Res.font.inter_italic, FontWeight.Normal, FontStyle.Italic),
)
