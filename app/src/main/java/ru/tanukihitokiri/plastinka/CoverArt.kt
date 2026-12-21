package ru.tanukihitokiri.plastinka

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import ru.tanukihitokiri.plastinka.ui.theme.Design
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.tanukihitokiri.plastinka.data.CoverLoader
import ru.tanukihitokiri.plastinka.data.Track

@Composable
fun CoverArt(track: Track, modifier: Modifier = Modifier, radius: Dp, letterSize: TextUnit) {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(null, track.albumId, track.path) {
        value = withContext(Dispatchers.IO) { CoverLoader.load(context.applicationContext, track.albumId, track.path) }
    }
    Box(modifier.clip(RoundedCornerShape(radius)).background(Design.high), contentAlignment = Alignment.Center) {
        if (image != null) Image(image!!, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text(track.artist.firstOrNull()?.uppercase() ?: "♪", color = Design.primary, fontSize = letterSize)
    }
}
