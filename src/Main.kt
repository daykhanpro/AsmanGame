package tm.yyldyz.game

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MaterialTheme(colorScheme = darkColorScheme()) { GameScreen() } }
    }
}

private class Obj(var x: Float, var y: Float, val v: Float, var dead: Boolean = false)
private class Star(val x: Float, var y: Float, val v: Float)

private class Game {
    var ship = 74f
    var score = 0
    var lives = 3
    var started = false
    var left = false
    var right = false
    var fire = false
    private var wait = 0f
    private var spawn = 1f
    val shots = mutableListOf<Obj>()
    val foes = mutableListOf<Obj>()
    val stars = List(40) { Star(Random.nextFloat() * 160, Random.nextFloat() * 240, 10 + Random.nextFloat() * 30) }
    val playing get() = started && lives > 0

    fun start() {
        ship = 74f; score = 0; lives = 3; wait = 0f; spawn = 1f
        shots.clear(); foes.clear(); started = true
    }

    fun update(dt: Float) {
        stars.forEach { it.y = (it.y + it.v * dt) % 240 }
        if (!playing) return
        if (left) ship -= 100 * dt
        if (right) ship += 100 * dt
        ship = ship.coerceIn(0f, 148f)
        wait -= dt
        spawn -= dt
        if (fire && wait <= 0) { shots += Obj(ship + 5, 214f, 180f); wait = 0.25f }
        if (spawn <= 0) {
            foes += Obj(Random.nextFloat() * 148, -8f, 25 + minOf(score / 10f, 60f))
            spawn = maxOf(0.35f, 1.1f - score / 600f)
        }
        shots.forEach { it.y -= it.v * dt }
        for (f in foes) {
            f.y += f.v * dt
            for (s in shots) {
                if (!f.dead && !s.dead && s.x < f.x + 12 && s.x + 2 > f.x && s.y < f.y + 8 && s.y + 6 > f.y) {
                    f.dead = true; s.dead = true; score += 10
                }
            }
            val crash = ship < f.x + 12 && ship + 12 > f.x && f.y + 8 > 220
            if (!f.dead && (crash || f.y > 232)) { f.dead = true; lives-- }
        }
        shots.removeAll { it.dead || it.y < -6 }
        foes.removeAll { it.dead }
    }
}

private fun DrawScope.px(c: Long, x: Float, y: Float, w: Float, h: Float) =
    drawRect(Color(c), Offset(x, y), Size(w, h))

@Composable
private fun GameScreen() {
    val game = remember { Game() }
    var tick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (true) withFrameNanos { now ->
            game.update(minOf((now - last) / 1e9f, 0.05f))
            last = now
            tick = now
        }
    }

    Column(
        Modifier.fillMaxSize().background(Color(0xFF0D1030)).safeDrawingPadding().padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        tick.let {
            Text("Hasap: ${game.score}    Jan: ${maxOf(game.lives, 0)}", color = Color.White)
        }
        Box(Modifier.weight(1f).padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.aspectRatio(2f / 3f).background(Color(0xFF05061A))) {
                tick
                scale(size.width / 160f, pivot = Offset.Zero) {
                    clipRect(0f, 0f, 160f, 240f) {
                        game.stars.forEach { px(0xFF6D73B8, it.x, it.y, 1f, 1f) }
                        if (game.started) {
                            val x = game.ship
                            px(0xFF7EE0FF, x + 5, 220f, 2f, 3f)
                            px(0xFF7EE0FF, x + 3, 223f, 6f, 4f)
                            px(0xFF7EE0FF, x, 227f, 12f, 3f)
                            game.shots.forEach { px(0xFFFFE066, it.x, it.y, 2f, 6f) }
                            game.foes.forEach {
                                px(0xFFFF6B8B, it.x + 2, it.y, 8f, 2f)
                                px(0xFFFF6B8B, it.x, it.y + 2, 12f, 4f)
                                px(0xFF05061A, it.x + 3, it.y + 3, 2f, 2f)
                                px(0xFF05061A, it.x + 7, it.y + 3, 2f, 2f)
                            }
                        }
                    }
                }
            }
            tick.let {
                if (!game.playing) Text(
                    if (game.started) "Oýun gutardy\nTäzeden: \"Ot aç\"" else "Ýyldyz goragçysy\n\"Ot aç\" bas",
                    color = Color.White, textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleLarge
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Hold("◀", Modifier.weight(1f)) { game.left = it }
            Hold("Ot aç", Modifier.weight(1f)) {
                if (it && !game.playing) game.start()
                game.fire = it
            }
            Hold("▶", Modifier.weight(1f)) { game.right = it }
        }
    }
}

@Composable
private fun Hold(label: String, modifier: Modifier, onChange: (Boolean) -> Unit) {
    Surface(
        modifier = modifier.height(72.dp).pointerInput(Unit) {
            detectTapGestures(onPress = {
                onChange(true)
                tryAwaitRelease()
                onChange(false)
            })
        },
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(12.dp)
    ) {
        Box(contentAlignment = Alignment.Center) { Text(label, style = MaterialTheme.typography.titleLarge) }
    }
}
