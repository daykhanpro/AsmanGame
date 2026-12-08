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

class Ship(val name: String, val price: Int, val color: Long, val wing: Long)

val SHIPS = listOf(
    Ship("Gök gämi", 0, 0xFF7EE0FF, 0xFF3AA8D8),
    Ship("Ýaşyl gämi", 100, 0xFF8CFF66, 0xFF3FA82E),
    Ship("Gülgüne gämi", 250, 0xFFFF6BCB, 0xFFB5368A),
    Ship("Altyn gämi", 500, 0xFFFFE066, 0xFFD89A1E)
)

@Composable
fun ShopScreen(back: () -> Unit) {
    val prefs = LocalContext.current.getSharedPreferences("asman", 0)
    var coins by remember { mutableIntStateOf(prefs.getInt("coins", 0)) }
    var sel by remember { mutableIntStateOf(prefs.getInt("ship", 0)) }
    BackHandler(onBack = back)
    SpacePage {
        Text("Dükan   ● $coins", color = GOLD, fontSize = 24.sp)
        SHIPS.forEachIndexed { i, s ->
            val owned = i == 0 || prefs.getBoolean("own$i", false)
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("▲ " + s.name, Modifier.weight(1f), color = Color(s.color))
                Button(enabled = sel != i && (owned || coins >= s.price), onClick = {
                    if (!owned) {
                        coins -= s.price
                        prefs.edit().putInt("coins", coins).putBoolean("own$i", true).apply()
                    }
                    sel = i
                    prefs.edit().putInt("ship", i).apply()
                }) { Text(if (sel == i) "Saýlandy" else if (owned) "Saýla" else "${s.price} ●") }
            }
        }
        Spacer(Modifier.weight(1f))
        Button(back) { Text("Yza") }
    }
}
