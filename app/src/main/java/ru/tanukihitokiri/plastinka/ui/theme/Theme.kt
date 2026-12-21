package ru.tanukihitokiri.plastinka.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Design {
    val background = Color(0xFF0D0E10); val surface = Color(0xFF1A1B1F)
    val high = Color(0xFF292A2E); val highest = Color(0xFF34353A)
    val primary = Color(0xFFFFD447); val onPrimary = Color(0xFF17140C)
    val text = Color(0xFFF6F6F7); val muted = Color(0xFF999BA5)
    val outline = Color(0xFF292A2F); val playerBackground = Color(0xFF101012)
    val active = primary.copy(alpha = .05f); val progressInactive = Color.White.copy(alpha = .19f)
    val listCover = 10.dp; val miniCover = 12.dp; val activeRow = 14.dp
    val search = 16.dp; val mini = 22.dp; val hero = 25.dp
}
private val colors = darkColorScheme(primary = Design.primary, onPrimary = Design.onPrimary, background = Design.background, surface = Design.surface, onBackground = Design.text, onSurface = Design.text, onSurfaceVariant = Design.muted, outlineVariant = Design.outline)
private val typography = Typography(displaySmall = TextStyle(fontSize = 31.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold), headlineMedium = TextStyle(fontSize = 27.sp, lineHeight = 35.sp, fontWeight = FontWeight.Bold), titleLarge = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.Bold), titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 23.sp), bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium), bodyMedium = TextStyle(fontSize = 15.sp), bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 17.sp), labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), labelMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), labelSmall = TextStyle(fontSize = 12.sp))
@Composable fun PlastinkaTheme(content: @Composable () -> Unit) { MaterialTheme(colorScheme = colors, typography = typography, content = content) }
