package ru.tanukihitokiri.plastinka.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import android.content.Intent
import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
import ru.tanukihitokiri.plastinka.PlayerController
import ru.tanukihitokiri.plastinka.ui.theme.Design

@Composable fun SettingsScreen(controller: PlayerController, onRefresh: () -> Unit) {
    val settings = controller.settings
    Column(Modifier.fillMaxSize().background(Design.background).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Text("Настройки", Modifier.padding(top=22.dp, bottom=14.dp), style=MaterialTheme.typography.displaySmall)
        Section("ОФОРМЛЕНИЕ")
        Column(Modifier.fillMaxWidth().background(Design.surface, RoundedCornerShape(18.dp)).padding(16.dp)) {
            Text("Цвет акцента", style=MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                listOf("green" to Color(0xFFB4FF2E), "purple" to Color(0xFFA855FF), "cyan" to Color(0xFF00E5FF)).forEach { (name,color) ->
                    Box(Modifier.size(40.dp).background(color, CircleShape).clickable { settings.setAccent(name); Design.accent = name }, contentAlignment=Alignment.Center) { if(settings.accent == name) Text("✓", color=Color.Black) }
                }
            }
        }
        Section("БИБЛИОТЕКА")
        Column(Modifier.background(Design.surface, RoundedCornerShape(18.dp))) {
            Text("Обновить медиатеку   ↻", Modifier.fillMaxWidth().clickable(onClick=onRefresh).padding(16.dp))
            SettingSwitch("Скрыть треки короче 30 с", settings.hideShort, settings::setHideShort)
        }
        Section("ВОСПРОИЗВЕДЕНИЕ")
        Column(Modifier.background(Design.surface, RoundedCornerShape(18.dp)).padding(bottom=12.dp)) {
            SettingSwitch("Без пауз (gapless)", settings.gapless, controller::setGapless)
            SettingSwitch("Плавное начало и конец", settings.fadeInOut, settings::setFadeInOut)
            Text("Таймер сна", Modifier.padding(horizontal=16.dp, vertical=8.dp), style=MaterialTheme.typography.bodyLarge)
            Row(Modifier.fillMaxWidth().padding(horizontal=12.dp), horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                listOf(0,15,30,45,60).forEach { min ->
                    val selected = if (min == 0) controller.sleepRemainingMin == 0 else controller.sleepRemainingMin > 0 && controller.sleepRemainingMin <= min && (min == 15 || controller.sleepRemainingMin > min - 15)
                    Box(Modifier.weight(1f).background(if(selected) Design.primary else Design.high, CircleShape).clickable { controller.setSleepTimer(min) }.padding(vertical=9.dp), contentAlignment=Alignment.Center) { Text(if(min==0) "Выкл" else "$min", color=if(selected) Design.onPrimary else Design.text, style=MaterialTheme.typography.labelSmall) }
                }
            }
            if(controller.sleepRemainingMin > 0) Text("Остановится через ${controller.sleepRemainingMin} мин", Modifier.padding(start=16.dp, top=8.dp), color=Design.muted, style=MaterialTheme.typography.bodySmall)
        }
        Section("ОНЛАЙН-ИСТОЧНИКИ")
        val context = LocalContext.current
        var token by remember(settings.yandexToken) { mutableStateOf(settings.yandexToken) }
        var clientId by remember(settings.jamendoClientId) { mutableStateOf(settings.jamendoClientId) }
        Column(Modifier.fillMaxWidth().background(Design.surface, RoundedCornerShape(18.dp)).padding(16.dp)) {
            Text("Токен Яндекс.Музыки")
            BasicTextField(token, { token = it }, Modifier.fillMaxWidth().background(Design.high, RoundedCornerShape(12.dp)).padding(12.dp), singleLine = true, textStyle = MaterialTheme.typography.bodyMedium.copy(color = Design.text))
            Text("Без токена Яндекс отдаёт 30-сек отрывок", color=Design.muted, style=MaterialTheme.typography.bodySmall)
            TextButton(onClick = { try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://oauth.yandex.ru/authorize?response_type=token&client_id=23cabbbdc6cd418abb4b39c32c41195d")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: ActivityNotFoundException) { Toast.makeText(context, "Браузер не найден", Toast.LENGTH_SHORT).show() } }) { Text("Получить токен") }
            Text("Ключ Jamendo")
            BasicTextField(clientId, { clientId = it }, Modifier.fillMaxWidth().background(Design.high, RoundedCornerShape(12.dp)).padding(12.dp), singleLine = true, textStyle = MaterialTheme.typography.bodyMedium.copy(color = Design.text))
            TextButton(onClick = { settings.setYandexToken(token); settings.setJamendoClientId(clientId); Toast.makeText(context, "Сохранено", Toast.LENGTH_SHORT).show() }) { Text("Сохранить") }
        }
        Section("О ПРИЛОЖЕНИИ")
        Column(Modifier.fillMaxWidth().background(Design.surface, RoundedCornerShape(18.dp)).padding(16.dp)) {
            Text("Версия  1.1.0")
            Spacer(Modifier.height(12.dp))
            Text("Исходный код", style=MaterialTheme.typography.bodyLarge)
            Text("https://github.com/TanukiHitokiri111/plastinka", color=Design.muted, style=MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(24.dp))
    }
}
@Composable private fun Section(title:String) { Text(title, Modifier.padding(start=4.dp, top=20.dp, bottom=10.dp), color=Design.muted, style=MaterialTheme.typography.labelMedium) }
@Composable private fun SettingSwitch(title:String, value:Boolean, onChange:(Boolean)->Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!value) }.padding(start=16.dp, end=12.dp, top=4.dp, bottom=4.dp), verticalAlignment=Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style=MaterialTheme.typography.bodyLarge)
        Switch(checked=value, onCheckedChange=onChange)
    }
}