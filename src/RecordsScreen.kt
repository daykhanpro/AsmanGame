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

fun topScores(s: String?): List<Int> = s.orEmpty().split(",").mapNotNull { it.toIntOrNull() }

@Composable
fun RecordsScreen(back: () -> Unit) {
    val prefs = LocalContext.current.getSharedPreferences("asman", 0)
    val list = topScores(prefs.getString("top", ""))
    BackHandler(onBack = back)
    SpacePage(scroll = true) {
        Text("Top 10", color = GOLD, fontSize = 24.sp)
        Spacer(Modifier.height(12.dp))
        if (list.isEmpty()) Text("Entek netije ýok", color = Color.White)
        list.forEachIndexed { i, v ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                Text("${i + 1}.", Modifier.weight(1f), color = Color.White)
                Text("★ $v", color = GOLD)
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(back) { Text("Yza") }
    }
}
