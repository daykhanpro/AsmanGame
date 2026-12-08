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
fun Chip(text: String) = Text(
    text, color = GOLD, fontSize = 13.sp,
    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0x22FFFFFF)).padding(10.dp, 5.dp)
)

@Composable
fun HomeScreen(open: (String) -> Unit) {
    val prefs = LocalContext.current.getSharedPreferences("asman", 0)
    SpacePage {
        Row(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip("★ Rekord: ${prefs.getInt("best", 0)}")
                Chip("● Teňňe: ${prefs.getInt("coins", 0)}")
            }
            Spacer(Modifier.weight(1f))
            Canvas(Modifier.size(44.dp).clip(RoundedCornerShape(22.dp)).background(Color(0x22FFFFFF))
                .clickable(onClickLabel = "Sazlamalar") { open("settings") }) {
                val r = size.width / 4
                for (i in 0..7) {
                    val d = Offset(cos(i * 0.785f), sin(i * 0.785f))
                    drawLine(Color.White, center + d * r, center + d * (r * 1.5f), r * 0.45f)
                }
                drawCircle(Color.White, r * 0.8f, style = Stroke(r * 0.45f))
            }
        }
        Spacer(Modifier.weight(1f))
        Logo(180.dp)
        Text("Ýyldyz goragçysy", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        Button({ open("game") }, Modifier.fillMaxWidth(0.7f).height(56.dp)) { Text("▶  Başla", fontSize = 20.sp) }
        Spacer(Modifier.height(10.dp))
        OutlinedButton({ open("shop") }, Modifier.fillMaxWidth(0.7f)) { Text("Dükan") }
        Spacer(Modifier.height(32.dp))
    }
}
