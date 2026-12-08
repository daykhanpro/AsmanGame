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
fun HelpScreen(back: () -> Unit) {
    BackHandler(onBack = back)
    val list = listOf(
        0xFFFFE066 to "Goşa ok", 0xFF66FFB2 to "Galkan: bir urgudan gorar",
        0xFFFF6BCB to "Goşmaça jan", 0xFFFF8A3D to "Partlama: duşmanlary ýok eder",
        0xFF4DD2FF to "Çalt ot açmak", 0xFFE0E0FF to "Üç tarapa ok",
        0xFFFF5C5C to "Yzarlaýan ok", 0xFF9A7CFF to "Lazer"
    )
    SpacePage(scroll = true) {
        Text("Kömek", color = Color.White, fontSize = 24.sp)
        Text("Barmagyňy süýşür, gämi özi ot açýar. Duşmany aşak geçirme!", color = Color.White)
        Spacer(Modifier.height(12.dp))
        list.forEach { (c, name) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(22.dp).background(Color(c)))
                Spacer(Modifier.width(12.dp))
                Text(name, color = Color.White)
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(back) { Text("Yza") }
    }
}
