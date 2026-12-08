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

class Ship(
    val name: String, val price: Int, val color: Long, val wing: Long, val trim: Long,
    val tier: Int, val guns: Int, val dmg: Int, val rate: Float, val life: Int
)

val SHIPS = listOf(
    Ship("Serçe", 0, 0xFF7EE0FF, 0xFF3AA8D8, 0xFFFFE066, 0, 1, 1, 0.25f, 0),
    Ship("Laçyn", 200, 0xFF8CFF66, 0xFF3FA82E, 0xFFE8FFD9, 1, 2, 1, 0.24f, 0),
    Ship("Şahin", 600, 0xFFFF6BCB, 0xFFB5368A, 0xFFFFD6F1, 2, 2, 1, 0.20f, 0),
    Ship("Bürgüt", 1200, 0xFFFFE066, 0xFFD89A1E, 0xFFFF6B3D, 3, 3, 1, 0.20f, 1),
    Ship("Ýolbars", 2500, 0xFFFF8A3D, 0xFFA83A12, 0xFFFFF2A8, 4, 3, 2, 0.20f, 1),
    Ship("Ýyldyrym", 4000, 0xFFB8C4FF, 0xFF4B3FD6, 0xFF4DF3FF, 5, 4, 2, 0.18f, 1),
    Ship("Aždarha", 7000, 0xFFFF4D5E, 0xFF5A0A1E, 0xFFFFC233, 6, 4, 3, 0.17f, 2),
    Ship("Humaý", 10000, 0xFFFFFFFF, 0xFF8A5CFF, 0xFF66FFE0, 7, 5, 3, 0.15f, 2)
)

@Composable
fun ShopScreen(back: () -> Unit) {
    val prefs = LocalContext.current.getSharedPreferences("asman", 0)
    var coins by remember { mutableIntStateOf(prefs.getInt("coins", 0)) }
    var sel by remember { mutableIntStateOf(prefs.getInt("ship", 0)) }
    BackHandler(onBack = back)
    SpacePage(scroll = true) {
        Text("Dükan   ● $coins", color = GOLD, fontSize = 24.sp)
        SHIPS.forEachIndexed { i, s ->
            val owned = i == 0 || prefs.getBoolean("own$i", false)
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(64.dp)) {
                    scale(size.width / 24f, pivot = Offset.Zero) { translate(6f, -212f) { drawShip(s, 0f) } }
                }
                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    Text(s.name, color = Color(s.color))
                    Text("Ok: ${s.guns}  Güýç: ${s.dmg}  Tizlik: ${(100 / (s.rate * 100) * 25).toInt()}%  Jan: +${s.life}", color = Color.Gray, fontSize = 12.sp)
                }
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
        Text("Güýçlendirmeler", color = Color.White, fontSize = 18.sp)
        listOf("+1 jan" to 300, "+1 bomba" to 200, "Uzak bonuslar" to 400).forEachIndexed { i, (name, price) ->
            var has by remember { mutableStateOf(prefs.getBoolean("up$i", false)) }
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(1f), color = Color.White)
                Button(enabled = !has && coins >= price, onClick = {
                    coins -= price
                    has = true
                    prefs.edit().putInt("coins", coins).putBoolean("up$i", true).apply()
                }) { Text(if (has) "Alyndy" else "$price ●") }
            }
        }
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(12.dp))
        Button(back) { Text("Yza") }
    }
}
