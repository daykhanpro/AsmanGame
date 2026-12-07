package tm.yyldyz.game

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback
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

private class Obj(var x: Float, var y: Float, val v: Float, var dead: Boolean = false, val kind: Int = 0, var hp: Int = 1, var dx: Float = 0f)
private class Star(val x: Float, var y: Float, val v: Float)

private class Bit(var x: Float, var y: Float, val dx: Float, val dy: Float, var life: Float)

private class Game {
    var ship = 74f
    var score = 0
    var lives = 3
    var started = false
    val bits = mutableListOf<Bit>()
    var shake = 0f
    var twin = 0f
    var shield = false
    val items = mutableListOf<Obj>()
    private var rest = 0f
    private var wait = 0f
    private var spawn = 1f
    val shots = mutableListOf<Obj>()
    val foes = mutableListOf<Obj>()
    val stars = List(40) { Star(Random.nextFloat() * 160, Random.nextFloat() * 240, 10 + Random.nextFloat() * 30) }
    val playing get() = started && lives > 0

    fun start() {
        ship = 74f; score = 0; lives = 3; wait = 0f; spawn = 1f
        shots.clear(); foes.clear(); bits.clear(); items.clear(); twin = 0f; shield = false; shake = 0f; started = true
    }

    fun move(dx: Float) {
        if (playing) ship = (ship + dx).coerceIn(0f, 148f)
    }

    fun tap() {
        if (!playing && rest <= 0) start()
    }

    private fun boom(x: Float, y: Float) {
        repeat(14) {
            bits += Bit(x, y, Random.nextFloat() * 100 - 50, Random.nextFloat() * 100 - 50, 0.5f)
        }
    }

    fun update(dt: Float) {
        rest -= dt
        shake = maxOf(0f, shake - dt)
        bits.forEach { it.x += it.dx * dt; it.y += it.dy * dt; it.life -= dt }
        bits.removeAll { it.life <= 0 }
        stars.forEach { it.y = (it.y + it.v * dt) % 240 }
        if (!playing) return
        wait -= dt
        spawn -= dt
        twin -= dt
        if (wait <= 0) {
            if (twin > 0) {
                shots += Obj(ship + 1, 214f, 180f)
                shots += Obj(ship + 9, 214f, 180f)
            } else shots += Obj(ship + 5, 214f, 180f)
            wait = 0.25f
        }
        items.forEach {
            it.y += it.v * dt
            if (it.x < ship + 12 && it.x + 8 > ship && it.y + 8 > 220 && it.y < 230) {
                it.dead = true
                if (it.kind == 0) twin = 8f else shield = true
            }
        }
        items.removeAll { it.dead || it.y > 240 }
        if (spawn <= 0) {
            val roll = Random.nextInt(100)
            val kind = if (score >= 150 && roll < 20) 2 else if (score >= 50 && roll < 50) 1 else 0
            val speed = 25 + minOf(score / 10f, 60f)
            foes += Obj(
                Random.nextFloat() * 148, -8f, if (kind == 2) speed * 0.6f else speed,
                kind = kind, hp = if (kind == 2) 3 else 1, dx = if (kind == 1) 45f else 0f
            )
            spawn = maxOf(0.35f, 1.1f - score / 600f)
        }
        shots.forEach { it.y -= it.v * dt }
        for (f in foes) {
            f.y += f.v * dt
            f.x += f.dx * dt
            if (f.x < 0 || f.x > 148) {
                f.x = f.x.coerceIn(0f, 148f)
                f.dx = -f.dx
            }
            for (s in shots) {
                if (!f.dead && !s.dead && s.x < f.x + 12 && s.x + 2 > f.x && s.y < f.y + 8 && s.y + 6 > f.y) {
                    s.dead = true
                    if (--f.hp <= 0) {
                        f.dead = true
                        score += if (f.kind == 2) 30 else if (f.kind == 1) 20 else 10
                        boom(f.x + 6, f.y + 4)
                        if (Random.nextInt(100) < 15) items += Obj(f.x + 2, f.y, 40f, kind = Random.nextInt(2))
                    }
                }
            }
            val crash = ship < f.x + 12 && ship + 12 > f.x && f.y + 8 > 220
            if (!f.dead && (crash || f.y > 232)) {
                f.dead = true
                if (shield) shield = false else lives--
                shake = 0.3f; boom(f.x + 6, minOf(f.y + 4, 232f))
                if (lives <= 0) rest = 0.8f
            }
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

    val haptic = LocalHapticFeedback.current

    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (true) withFrameNanos { now ->
            val before = game.lives
            game.update(minOf((now - last) / 1e9f, 0.05f))
            if (game.lives < before) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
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
        Box(
            Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp).pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    game.tap()
                    do {
                        val event = awaitPointerEvent()
                        event.changes.firstOrNull { it.pressed }?.let {
                            game.move(it.positionChange().x * 220f / size.width)
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.aspectRatio(2f / 3f).background(Color(0xFF05061A))) {
                tick
                scale(size.width / 160f, pivot = Offset.Zero) {
                    clipRect(0f, 0f, 160f, 240f) {
                        val q = if (game.shake > 0) Random.nextFloat() * 4 - 2 else 0f
                        translate(q, -q) {
                        game.stars.forEach { px(0xFF6D73B8, it.x, it.y, 1f, 1f) }
                        if (game.started) {
                            val x = game.ship
                            px(0xFF7EE0FF, x + 5, 220f, 2f, 3f)
                            px(0xFF7EE0FF, x + 3, 223f, 6f, 4f)
                            px(0xFF7EE0FF, x, 227f, 12f, 3f)
                            game.shots.forEach { px(0xFFFFE066, it.x, it.y, 2f, 6f) }
                            if (game.shield) px(0xFF66FFB2, x - 2, 217f, 16f, 2f)
                            game.items.forEach {
                                px(if (it.kind == 0) 0xFFFFE066 else 0xFF66FFB2, it.x, it.y, 8f, 8f)
                                if (it.kind == 0) {
                                    px(0xFF05061A, it.x + 2, it.y + 2, 1f, 4f)
                                    px(0xFF05061A, it.x + 5, it.y + 2, 1f, 4f)
                                } else px(0xFF05061A, it.x + 3, it.y + 3, 2f, 2f)
                            }
                            game.foes.forEach {
                                val c = when (it.kind) { 1 -> 0xFFC58BFF; 2 -> 0xFFFF8A3D; else -> 0xFFFF6B8B }
                                px(c, it.x + 2, it.y, 8f, 2f)
                                px(c, it.x, it.y + 2, 12f, 4f)
                                px(0xFF05061A, it.x + 3, it.y + 3, 2f, 2f)
                                px(0xFF05061A, it.x + 7, it.y + 3, 2f, 2f)
                            }
                        }
                        game.bits.forEach { px(0xFFFFB347, it.x, it.y, 2f, 2f) }
                        }
                    }
                }
            }
            tick.let {
                if (!game.playing) Text(
                    if (game.started) "Oýun gutardy\nTäzeden: ekrana bas" else "Ýyldyz goragçysy\nBaşlamak üçin bas",
                    color = Color.White, textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleLarge
                )
            }
        }
        Text("Barmagyňy süýşür, gämi özi ot açýar", color = Color.White)
    }
}
