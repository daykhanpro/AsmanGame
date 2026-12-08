package tm.yyldyz.game

import android.os.Bundle
import androidx.activity.*
import androidx.activity.compose.*
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlin.math.*

@Composable
fun SplashScreen(done: () -> Unit) {
    val p = remember { Animatable(0f) }
    var skipped by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        p.animateTo(1f, tween(10000, easing = LinearEasing))
        if (!skipped) done()
    }
    Box(Modifier.fillMaxSize().clickable { if (!skipped) { skipped = true; done() } }) {
    SpacePage {
        Spacer(Modifier.weight(1f))
        Logo(200.dp)
        Spacer(Modifier.height(20.dp))
        Text("Ýyldyz goragçysy", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        Text("${(p.value * 100).toInt()}%", color = GOLD, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth(0.8f).height(14.dp).clip(RoundedCornerShape(7.dp)).background(Color(0x33FFFFFF))) {
            Box(Modifier.fillMaxWidth(p.value).fillMaxHeight().clip(RoundedCornerShape(7.dp))
                .background(Brush.horizontalGradient(listOf(CYAN, Color(0xFF9A7CFF), Color(0xFFFF6BCB)))))
        }
        Spacer(Modifier.height(40.dp))
    }
    }
}
