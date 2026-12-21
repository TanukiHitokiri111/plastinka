package ru.tanukihitokiri.plastinka.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Design {
    val background = Color(0xFF08060D); val surface = Color(0xFF160F24)
    val high = Color(0xFF21163A); val highest = Color(0xFF2C1E4D)
    var accent by mutableStateOf("green")
    val primary: Color get() = when (accent) { "purple" -> Color(0xFFA855FF); "cyan" -> Color(0xFF00E5FF); else -> Color(0xFFB4FF2E) }
    val onPrimary = Color(0xFF0A0D04)
    val secondary = Color(0xFFA855FF); val onSecondary = Color(0xFF0E0518); val tertiary = Color(0xFF00E5FF)
    val text = Color(0xFFF3F0FA); val muted = Color(0xFF9A8FB5)
    val outline = Color(0xFF2A1F42); val playerBackground = Color(0xFF0C0914)
    val active: Color get() = primary.copy(alpha = .08f)
    val progressInactive = Color.White.copy(alpha = .16f)
    val listCover = 10.dp; val miniCover = 12.dp; val activeRow = 14.dp
    val search = 16.dp; val mini = 22.dp; val hero = 25.dp
}
private val colors get() = darkColorScheme(primary = Design.primary, onPrimary = Design.onPrimary, secondary = Design.secondary, onSecondary = Design.onSecondary, tertiary = Design.tertiary, background = Design.background, surface = Design.surface, onBackground = Design.text, onSurface = Design.text, onSurfaceVariant = Design.muted, outlineVariant = Design.outline)
private val typography = Typography(displaySmall = TextStyle(fontSize = 31.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold), headlineMedium = TextStyle(fontSize = 27.sp, lineHeight = 35.sp, fontWeight = FontWeight.Bold), titleLarge = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.Bold), titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 23.sp), bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium), bodyMedium = TextStyle(fontSize = 15.sp), bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 17.sp), labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), labelMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), labelSmall = TextStyle(fontSize = 12.sp))
@Composable fun PlastinkaTheme(content: @Composable () -> Unit) { MaterialTheme(colorScheme = colors, typography = typography, content = content) }
