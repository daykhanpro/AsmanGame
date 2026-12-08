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
fun SettingsScreen(back: () -> Unit) {
    val prefs = LocalContext.current.getSharedPreferences("asman", 0)
    var sound by remember { mutableStateOf(prefs.getBoolean("sound", true)) }
    var music by remember { mutableStateOf(prefs.getBoolean("music", true)) }
    var musicVol by remember { mutableFloatStateOf(prefs.getFloat("musicVol", 1f)) }
    var sfxVol by remember { mutableFloatStateOf(prefs.getFloat("sfxVol", 1f)) }
    var haptic by remember { mutableStateOf(prefs.getBoolean("haptic", true)) }
    var diff by remember { mutableIntStateOf(prefs.getInt("diff", 1)) }
    val ctx = LocalContext.current
    BackHandler(onBack = back)
    @Composable
    fun Toggle(name: String, on: Boolean, set: (Boolean) -> Unit) =
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f), color = Color.White)
            Switch(on, set)
        }
    SpacePage {
        Text("Sazlamalar", color = Color.White, fontSize = 24.sp)
        Toggle("Ses effektleri", sound) { sound = it; prefs.edit().putBoolean("sound", it).apply() }
        Toggle("Aýdym", music) { music = it; prefs.edit().putBoolean("music", it).apply(); if (it) Music.play(ctx) else Music.stop() }
        Text("Aýdymyň gatylygy", color = Color.White)
        Slider(musicVol, { musicVol = it; Music.setVolume(it); prefs.edit().putFloat("musicVol", it).apply() })
        Text("Effektleriň gatylygy", color = Color.White)
        Slider(sfxVol, { sfxVol = it; Sfx.volume = it; prefs.edit().putFloat("sfxVol", it).apply() })
        Toggle("Titreme", haptic) { haptic = it; prefs.edit().putBoolean("haptic", it).apply() }
        OutlinedButton({ diff = (diff + 1) % 3; prefs.edit().putInt("diff", diff).apply() }) {
            Text("Kynlyk: " + listOf("Aňsat", "Orta", "Kyn")[diff])
        }
        Spacer(Modifier.weight(1f))
        Button(back) { Text("Yza") }
    }
}
