package tm.yyldyz.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import android.content.Context
import java.io.File
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.sin
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.shape.CircleShape
import kotlin.math.cos
import kotlin.random.Random
import androidx.activity.compose.BackHandler

var activeGame: Game? = null

fun DrawScope.px(c: Long, x: Float, y: Float, w: Float, h: Float) =
    drawRect(Color(c), Offset(x, y), Size(w, h))

fun DrawScope.pxA(c: Long, a: Float, x: Float, y: Float, w: Float, h: Float) =
    drawRect(Color(c).copy(alpha = a), Offset(x, y), Size(w, h))

fun DrawScope.poly(c: Long, vararg p: Float) = drawPath(Path().apply {
    moveTo(p[0], p[1])
    for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1])
    close()
}, Color(c))

@Composable
fun GameScreen(onExit: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("asman", 0) }
    val game = remember {
        Game().also { g ->
            g.best = prefs.getInt("best", 0)
            g.coins = prefs.getInt("coins", 0)
            g.diff = prefs.getInt("diff", 1)
            g.hapticOn = prefs.getBoolean("haptic", true)
            g.onCoins = { v -> prefs.edit().putInt("coins", v).apply() }
            g.soundOn = prefs.getBoolean("sound", true)
            g.onBest = { v -> prefs.edit().putInt("best", v).apply() }
            g.sfx = { id -> if (g.soundOn) Sfx.play(id) }
            activeGame = g
            g.level = prefs.getInt("level", 1)
            g.onLevel = { v -> prefs.edit().putInt("level", v).apply() }
            g.shipDef = SHIPS.getOrElse(prefs.getInt("ship", 0)) { SHIPS[0] }
            g.extraLife = g.shipDef.life + if (prefs.getBoolean("up0", false)) 1 else 0
            g.extraBomb = if (prefs.getBoolean("up1", false)) 1 else 0
            g.bonus = if (prefs.getBoolean("up2", false)) 1.5f else 1f
            g.onEnd = { v -> prefs.edit().putString("top", (topScores(prefs.getString("top", "")) + v).sortedDescending().take(10).joinToString(",")).apply() }
            g.start()
        }
    }
    val ship = remember { SHIPS[prefs.getInt("ship", 0)] }
    BackHandler { if (game.playing) game.paused = true else { game.toMenu(); onExit() } }
    var tick by remember { mutableLongStateOf(0L) }

    val haptic = LocalHapticFeedback.current

    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (true) withFrameNanos { now ->
            val before = game.lives
            val had = game.shield
            game.update(minOf((now - last) / 1e9f, 0.05f))
            if (game.hapticOn && (game.lives < before || (had && !game.shield))) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            last = now
            tick = now
        }
    }

    Column(
        Modifier.fillMaxSize().background(Color(0xFF0D1030)).safeDrawingPadding().padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        tick.let {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Chip("★ ${game.score}")
                        Chip("● ${game.coins}")
                        Chip("♥".repeat(maxOf(game.lives, 0)))
                    }
                    Text("Dereje ${game.level}  •  Rekord ${game.best}  •  x${game.mult}  •  ${if (game.boss != null) "BOSS" else "${game.kills}/${if (game.level % 5 == 0) game.need / 2 else game.need}"}", color = Color.White)
                }
                if (game.playing) {
                    TextButton(onClick = { game.paused = true }) { Text("II") }
                }
            }
        }
        Box(
            Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp).pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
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
            Canvas(Modifier.aspectRatio(2f / 3f)) {
                tick
                scale(size.width / 160f, pivot = Offset.Zero) {
                    clipRect(0f, 0f, 160f, 240f) {
                        val pal = (game.level - 1) % BG.size
                        px(BG[pal], 0f, 0f, 160f, 240f)
                        val q = if (game.shake > 0) Random.nextFloat() * 4 - 2 else 0f
                        translate(q, -q) {
                            game.stars.forEach { pxA(STAR[pal], it.alpha, it.x, it.y, it.size, it.size) }
                            if (game.started) {
                                val x = game.ship
                                val fl = 3f + Random.nextFloat() * 4f
                                px(0xFFFF6B3D, x + 4, 230f, 4f, fl)
                                px(0xFFFFE066, x + 5, 230f, 2f, fl * 0.6f)
                                drawShip(ship, x)
                                if (game.muzzle > 0f) {
                                    pxA(0xFFFFFFFF, 0.9f, x + 3, 212f, 6f, 6f)
                                    pxA(0xFFFFE066, 0.6f, x + 1, 214f, 10f, 4f)
                                }
                                if (game.laser > 0f) pxA(0xFF9A7CFF, 0.7f, x + 5, 0f, 2f, 218f)
                                game.shots.forEach {
                                    val w = if (it.hp > 1) 3f else 2f
                                    px(if (it.kind == 1) 0xFFFF7A3D else if (ship.dmg > 1) ship.trim else 0xFFFFE066, it.x, it.y, w, 6f)
                                }
                                if (game.zapT > 0f) {
                                    if (game.zapT > 0.4f) pxA(0xFFFF4D4D, 0.18f, game.zapX, 0f, 14f, 240f)
                                    else pxA(0xFFB8F4FF, 0.85f, game.zapX + 2, 0f, 10f, 240f)
                                }
                                if (game.shield) {
                                    val pu = 0.35f + 0.25f * sin(game.time * 8f)
                                    pxA(0xFF66FFB2, pu, x - 3, 214f, 18f, 18f)
                                    px(0xFF66FFB2, x - 3, 214f, 18f, 1f)
                                    px(0xFF66FFB2, x - 3, 231f, 18f, 1f)
                                }
                                game.items.forEach { m ->
                                    val ic = when (m.kind) {
                                        0 -> 0xFFFFE066
                                        1 -> 0xFF66FFB2
                                        2 -> 0xFFFF6BCB
                                        3 -> 0xFFFF8A3D
                                        5 -> 0xFFE0E0FF
                                        6 -> 0xFFFF5C5C
                                        7 -> 0xFF9A7CFF
                                        else -> 0xFF4DD2FF
                                    }
                                    px(ic, m.x, m.y, 8f, 8f)
                                    when (m.kind) {
                                        0 -> {
                                            px(0xFF05061A, m.x + 2, m.y + 2, 1f, 4f)
                                            px(0xFF05061A, m.x + 5, m.y + 2, 1f, 4f)
                                        }
                                        2 -> {
                                            px(0xFF05061A, m.x + 3, m.y + 1, 2f, 6f)
                                            px(0xFF05061A, m.x + 1, m.y + 3, 6f, 2f)
                                        }
                                        3 -> px(0xFF05061A, m.x + 2, m.y + 2, 4f, 4f)
                                        4 -> {
                                            px(0xFF05061A, m.x + 3, m.y + 1, 2f, 2f)
                                            px(0xFF05061A, m.x + 3, m.y + 5, 2f, 2f)
                                        }
                                        else -> px(0xFF05061A, m.x + 3, m.y + 3, 2f, 2f)
                                    }
                                }
                                game.foes.forEach { f ->
                                    val c = when (f.kind) {
                                        1 -> 0xFFC58BFF
                                        2 -> 0xFFFF8A3D
                                        3 -> 0xFF4D9EFF
                                        4 -> 0xFF8CFF66
                                        5 -> 0xFFFFE066
                                        6 -> 0xFF00E5C3
                                        else -> 0xFFFF6B8B
                                    }
                                    val o = Offset(f.x + 6, f.y + 4)
                                    when (f.kind) {
                                        7 -> { px(0xFF8A93A8, f.x, f.y, 12f, 8f); px(0xFFD9531E, f.x + 4, f.y + 6, 4f, 5f) }
                                        8 -> poly(0xFFFF4DF0, f.x + 6, f.y - 1, f.x + 13, f.y + 4, f.x + 6, f.y + 10, f.x - 1, f.y + 4)
                                        9 -> poly(0xFFE03131, f.x, f.y, f.x + 12, f.y, f.x + 6, f.y + 11)
                                        10 -> { drawCircle(Color(0xFF8B5E3C), 6f, o); drawCircle(Color(0xFF5C3A22), 2f, o + Offset(-2f, 1f)) }
                                        11 -> {
                                            px(0xFFB0B0B0, f.x - 1, f.y + 3, 14f, 2f); px(0xFFB0B0B0, f.x + 5, f.y - 3, 2f, 14f)
                                            drawCircle(Color(0xFF555B6E), 5f, o)
                                        }
                                        else -> poly(c, f.x, f.y, f.x + 4, f.y + 2, f.x + 8, f.y + 2, f.x + 12, f.y, f.x + 10, f.y + 6, f.x + 6, f.y + 9, f.x + 2, f.y + 6)
                                    }
                                    drawCircle(Color(0xFF05061A), 2.2f, Offset(f.x + 6, f.y + 4))
                                    drawCircle(Color.White, 0.9f, Offset(f.x + 6, f.y + 4.5f))
                                    if (f.hp > 1) px(0xFFFFFFFF, f.x + 3, f.y - 2, minOf(f.hp * 2f, 12f), 1f)
                                }
                                game.foeShots.forEach { px(0xFFFF4D4D, it.x, it.y, 3f, 5f) }
                                game.boss?.let { b ->
                                    val k = game.bossLvl % 5
                                    val main = longArrayOf(0xFFB5179E, 0xFF2E7DD1, 0xFF2FA84F, 0xFFD9531E, 0xFF7B4BD6)[k]
                                    val dark = longArrayOf(0xFF7A0F6B, 0xFF174A82, 0xFF1B6330, 0xFF8A2F0C, 0xFF45278A)[k]
                                    poly(dark, b.x, b.y, b.x + 12, b.y + 5, b.x + 6, b.y + 18)
                                    poly(dark, b.x + 40, b.y, b.x + 28, b.y + 5, b.x + 34, b.y + 18)
                                    when (k) {
                                        1 -> poly(main, b.x + 20, b.y - 3, b.x + 36, b.y + 8, b.x + 20, b.y + 19, b.x + 4, b.y + 8)
                                        2 -> poly(main, b.x + 11, b.y, b.x + 29, b.y, b.x + 37, b.y + 8, b.x + 29, b.y + 16, b.x + 11, b.y + 16, b.x + 3, b.y + 8)
                                        3 -> poly(main, b.x + 3, b.y, b.x + 37, b.y, b.x + 20, b.y + 20)
                                        else -> drawOval(Color(main), Offset(b.x + 5, b.y), Size(30f, 16f))
                                    }
                                    drawCircle(Color(0xFFFFE066), 3f, Offset(b.x + 14, b.y + 7))
                                    drawCircle(Color(0xFFFFE066), 3f, Offset(b.x + 26, b.y + 7))
                                    px(0xFF3A3A5A, 20f, 2f, 120f, 3f)
                                    px(0xFFFF4D4D, 20f, 2f, 120f * b.hp.coerceAtLeast(0) / b.maxHp, 3f)
                                }
                            }
                            game.bits.forEach { pxA(it.color, (it.life / it.maxLife).coerceIn(0f, 1f), it.x, it.y, it.size, it.size) }
                        }
                    }
                    if (game.flash > 0f) pxA(0xFFFF2020, game.flash.coerceAtMost(0.35f), 0f, 0f, 160f, 240f)
                }
            }
            tick.let {
                if (game.playing && game.bannerT > 0f) Text(
                    game.banner,
                    color = Color(0xFFFFE066),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 40.dp)
                )
                when {
                    game.lives <= 0 -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            (if (game.newRecord) "Täze rekord: ${game.best}!\n" else "") +
                                "Oýun gutardy\nHasap: ${game.score}",
                            color = Color.White, textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.titleLarge
                        )
                        if (game.rest <= 0f) {
                            Spacer(Modifier.height(16.dp))
                            Button(onClick = { game.start() }) { Text("Dereje ${game.level} täzeden") }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = { game.toMenu(); onExit() }) { Text("Baş menýu") }
                        }
                    }
                    game.paused -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "Duruldy", color = Color.White, textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = { game.paused = false }) { Text("Dowam et") }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { game.toMenu(); onExit() }) { Text("Baş menýu") }
                    }
                    else -> {}
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Barmagyňy süýşür", Modifier.weight(1f), color = Color.Gray)
            tick.let {
                Button(
                    onClick = { game.bomb() }, enabled = game.playing && game.bombs > 0,
                    modifier = Modifier.size(72.dp), shape = CircleShape,
                    contentPadding = PaddingValues(0.dp)
                ) { Text("💣 ${game.bombs}") }
            }
        }
    }
}

fun DrawScope.drawShip(s: Ship, x: Float) {
    fun both(c: Long, vararg p: Float) {
        poly(c, *FloatArray(p.size) { if (it % 2 == 0) x + 6 - p[it] else p[it] })
        poly(c, *FloatArray(p.size) { if (it % 2 == 0) x + 6 + p[it] else p[it] })
    }
    val t = s.tier
    if (t >= 6) drawCircle(Color(s.trim).copy(alpha = 0.18f), 11f, Offset(x + 6, 224f))
    both(s.wing, 1f, 220f, 7f + t * 0.4f, 230f, 7f + t * 0.4f, 232f, 1f, 229f)
    if (t >= 2) both(s.trim, 7f, 224f, 8f, 224f, 8.5f, 232f, 6.5f, 232f)
    if (t >= 3) both(s.color, 1f, 217f, 5f, 222f, 4f, 223f, 1f, 222f)
    if (t >= 4) both(s.wing, 2f, 227f, 6f, 235f, 2f, 232f)
    if (t >= 5) both(s.trim, 4f, 218f, 5f, 218f, 5f, 227f, 4f, 227f)
    both(s.color, 0f, 213f, 2f, 220f, 3.5f, 231f, 0f, 230f)
    if (t >= 1) both(s.trim, 0f, 227f, 3f, 231f, 2f, 232f, 0f, 230f)
    drawOval(Color.White, Offset(x + 4.8f, 219f), Size(2.4f, 5f))
}
