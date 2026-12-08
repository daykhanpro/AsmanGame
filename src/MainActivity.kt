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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Sfx.init(this)
        Sfx.volume = getSharedPreferences("asman", 0).getFloat("sfxVol", 1f)
        enableEdgeToEdge()
        setContent { MaterialTheme(colorScheme = darkColorScheme()) { App() } }
    }
    override fun onPause() {
        super.onPause()
        activeGame?.let {
            if (it.started) it.save()
            if (it.playing) it.paused = true
        }
        Music.stop()
    }
    override fun onResume() {
        super.onResume()
        if (getSharedPreferences("asman", 0).getBoolean("music", true)) Music.play(this)
    }
    override fun onDestroy() { super.onDestroy(); Sfx.release() }
}

@Composable
fun App() {
    var page by rememberSaveable { mutableStateOf("splash") }
    val home = { page = "home" }
    Crossfade(page, label = "page") {
        when (it) {
            "splash" -> SplashScreen(home)
            "home" -> HomeScreen { p -> page = p }
            "settings" -> SettingsScreen(home)
            "shop" -> ShopScreen(home)
            "help" -> HelpScreen(home)
            "top" -> RecordsScreen(home)
            else -> GameScreen(home)
        }
    }
}
