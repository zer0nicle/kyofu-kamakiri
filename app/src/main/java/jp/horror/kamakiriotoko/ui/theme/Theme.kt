package jp.horror.kamakiriotoko.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Night = Color(0xFF07060A)
val Blood = Color(0xFF8E1E2A)
val Ember = Color(0xFFC9A36A)
val Mist = Color(0xFFD9D0C1)
val Panel = Color(0xCC120E14)
val EyeGlow = Color(0xFFC6FF4A)

private val Scheme = darkColorScheme(
    primary = Ember,
    onPrimary = Color(0xFF1A120C),
    secondary = Blood,
    background = Night,
    surface = Color(0xFF141018),
    onBackground = Mist,
    onSurface = Mist,
)

@Composable
fun KamakiriTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Scheme,
        content = content,
    )
}
