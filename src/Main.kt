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
import kotlin.math.cos
import kotlin.random.Random

private var activeGame: Game? = null

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Sfx.init(this)
        enableEdgeToEdge()
        setContent { MaterialTheme(colorScheme = darkColorScheme()) { GameScreen() } }
    }

    override fun onPause() {
        super.onPause()
        val g = activeGame
        if (g != null && g.playing) g.paused = true
    }

    override fun onDestroy() {
        super.onDestroy()
        Sfx.release()
    }
}

// ---------- Sesler ----------
private const val S_SHOOT = 0
private const val S_BOOM = 1
private const val S_HURT = 2
private const val S_POWER = 3
private const val S_BOSS = 4
private const val S_LEVEL = 5

private object Sfx {
    private const val RATE = 22050
    private var pool: SoundPool? = null
    private val ids = HashMap<Int, Int>()

    private fun build(f1: Float, f2: Float, ms: Int, noise: Boolean, square: Boolean, vol: Float): ShortArray {
        val n = RATE * ms / 1000
        val out = ShortArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val p = i.toFloat() / n
            val f = f1 + (f2 - f1) * p
            phase += 2.0 * Math.PI * f / RATE
            val v: Float = when {
                noise -> Random.nextFloat() * 2f - 1f
                square -> if (sin(phase) > 0) 1f else -1f
                else -> sin(phase).toFloat()
            }
            out[i] = (v * (1f - p) * vol * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun wav(data: ShortArray): ByteArray {
        val bb = ByteBuffer.allocate(44 + data.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        bb.put("RIFF".toByteArray()); bb.putInt(36 + data.size * 2)
        bb.put("WAVE".toByteArray()); bb.put("fmt ".toByteArray())
        bb.putInt(16); bb.putShort(1); bb.putShort(1)
        bb.putInt(RATE); bb.putInt(RATE * 2); bb.putShort(2); bb.putShort(16)
        bb.put("data".toByteArray()); bb.putInt(data.size * 2)
        data.forEach { bb.putShort(it) }
        return bb.array()
    }

    private fun add(ctx: Context, id: Int, data: ShortArray) {
        try {
            val f = File(ctx.cacheDir, "sfx_$id.wav")
            f.writeBytes(wav(data))
            ids[id] = pool!!.load(f.absolutePath, 1)
        } catch (e: Exception) {
        }
    }

    fun init(ctx: Context) {
        if (pool != null) return
        pool = SoundPool.Builder().setMaxStreams(8)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            ).build()
        add(ctx, S_SHOOT, build(1200f, 700f, 50, false, true, 0.12f))
        add(ctx, S_BOOM, build(0f, 0f, 220, true, false, 0.35f))
        add(ctx, S_HURT, build(200f, 80f, 250, false, true, 0.3f))
        add(ctx, S_POWER, build(500f, 1200f, 180, false, false, 0.3f))
        add(ctx, S_BOSS, build(120f, 60f, 700, false, true, 0.3f))
        add(ctx, S_LEVEL, build(600f, 1400f, 400, false, false, 0.3f))
    }

    fun play(id: Int) {
        val sid = ids[id] ?: return
        try { pool?.play(sid, 1f, 1f, 1, 0, 1f) } catch (e: Exception) { }
    }

    fun release() {
        try { pool?.release() } catch (e: Exception) { }
        pool = null
        ids.clear()
    }
}

// ---------- Oyun ----------
private class Obj(
    var x: Float, var y: Float, val v: Float, var dead: Boolean = false,
    val kind: Int = 0, var hp: Int = 1, var dx: Float = 0f, var t: Float = 0f
)

private class Boss(var x: Float, var y: Float, val maxHp: Int, var hp: Int, var dx: Float, var fire: Float) { var burst = 0 }
private class Star(val x: Float, var y: Float, val v: Float, val size: Float, val alpha: Float)
private class Bit(var x: Float, var y: Float, val dx: Float, val dy: Float, var life: Float,
                  val color: Long = 0xFFFFB347, val maxLife: Float = life, val size: Float = 2f)

private val BG = longArrayOf(0xFF05061A, 0xFF12062A, 0xFF04201A, 0xFF2A0A0A, 0xFF0A1A33)
private val STAR = longArrayOf(0xFF6D73B8, 0xFFB88DFF, 0xFF6FD8B0, 0xFFFF9A7A, 0xFF7EC8FF)

private class Game {
    var ship = 74f
    var score = 0
    var lives = 3
    var started = false
    var paused = false
    var soundOn = true
    var best = 0
    var newRecord = false
    var onBest: (Int) -> Unit = {}
    var sfx: (Int) -> Unit = {}
    var rest = 0f
        private set
    var banner = ""
    var bannerT = 0f
    val bits = mutableListOf<Bit>()
    var shake = 0f
    var flash = 0f
    var combo = 0
    var comboT = 0f
    var coins = 0
    var bombs = 1
    var diff = 1
    var triple = 0f
    var homing = 0f
    var laser = 0f
    var laserT = 0f
    var hapticOn = true
    var onCoins: (Int) -> Unit = {}
    private val spawnQ = mutableListOf<Obj>()
    val mult get() = minOf(1 + combo / 5, 5)
    val dm get() = when (diff) { 0 -> 0.8f; 2 -> 1.3f; else -> 1f }
    var muzzle = 0f
    var time = 0f
    var twin = 0f
    var rapid = 0f
    var shield = false
    var boss: Boss? = null
    var bossLvl = 0
    var nextBoss = 200
    val level get() = bossLvl + 1
    val items = mutableListOf<Obj>()
    private var wait = 0f
    private var spawn = 1f
    val shots = mutableListOf<Obj>()
    val foes = mutableListOf<Obj>()
    val foeShots = mutableListOf<Obj>()
    val stars = List(60) { i ->
        when (i % 3) {
            0 -> Star(Random.nextFloat() * 160, Random.nextFloat() * 240, 8f + Random.nextFloat() * 6, 1f, 0.35f)
            1 -> Star(Random.nextFloat() * 160, Random.nextFloat() * 240, 20f + Random.nextFloat() * 10, 1f, 0.7f)
            else -> Star(Random.nextFloat() * 160, Random.nextFloat() * 240, 45f + Random.nextFloat() * 20, 2f, 1f)
        }
    }
    val playing get() = started && lives > 0 && !paused

    fun start() {
        ship = 74f; score = 0; lives = when (diff) { 0 -> 4; 2 -> 2; else -> 3 }; bombs = 1; combo = 0; comboT = 0f; triple = 0f; homing = 0f; laser = 0f; wait = 0f; spawn = 1f; rest = 0f
        shots.clear(); foes.clear(); bits.clear(); items.clear(); foeShots.clear()
        twin = 0f; rapid = 0f; shield = false; shake = 0f; flash = 0f; muzzle = 0f
        boss = null; bossLvl = 0; nextBoss = 200; newRecord = false
        paused = false; started = true
        banner = "Dereje 1"; bannerT = 1.5f
    }

    fun toMenu() {
        onCoins(coins)
        started = false
        paused = false
        shots.clear(); foes.clear(); items.clear(); foeShots.clear(); bits.clear()
        boss = null
    }

    private fun addScore(base: Int) {
        combo++
        comboT = 2f
        score += base * mult
    }

    private fun hitFoe(f: Obj, dmg: Int) {
        f.hp -= dmg
        if (f.hp <= 0 && !f.dead) {
            f.dead = true
            addScore(when (f.kind) { 2 -> 30; 3 -> 25; 6 -> 25; 5 -> 20; 1 -> 20; 4 -> 15; else -> 10 })
            coins++
            boom(f.x + 6, f.y + 4)
            sfx(S_BOOM)
            if (f.kind == 6 && dmg < 99) {
                spawnQ += Obj(f.x, f.y, f.v, dx = -40f, t = 1f)
                spawnQ += Obj(f.x + 6, f.y, f.v, dx = 40f, t = 1f)
            }
            if (Random.nextInt(100) < 15) items += Obj(f.x + 2, f.y, 40f, kind = Random.nextInt(8))
        }
    }

    fun bomb() {
        if (!playing || bombs <= 0) return
        bombs--
        for (f in foes) hitFoe(f, 99)
        foeShots.clear()
        boss?.let { it.hp -= 15 }
        shake = 0.4f
        flash = 0.2f
        sfx(S_BOOM)
    }

    fun move(dx: Float) {
        if (playing) ship = (ship + dx).coerceIn(0f, 148f)
    }

    private fun boom(x: Float, y: Float) {
        val cols = longArrayOf(0xFFFFE066, 0xFFFFB347, 0xFFFF6B3D, 0xFFFFFFFF)
        repeat(22) {
            val l = 0.4f + Random.nextFloat() * 0.5f
            bits += Bit(x, y, Random.nextFloat() * 120 - 60, Random.nextFloat() * 120 - 60, l,
                cols[Random.nextInt(cols.size)], l, 1f + Random.nextFloat() * 2f)
        }
    }

    private fun hurt(x: Float, y: Float) {
        if (shield) shield = false else lives--
        combo = 0
        shake = 0.3f
        flash = 0.35f
        boom(x, y)
        sfx(S_HURT)
        if (lives <= 0) {
            rest = 1f
            onCoins(coins)
            if (score > best) {
                best = score
                newRecord = true
                onBest(best)
            }
        }
    }

    private fun pick(kind: Int) {
        sfx(S_POWER)
        when (kind) {
            0 -> twin = 8f
            1 -> shield = true
            2 -> lives = minOf(lives + 1, 5)
            3 -> {
                for (f in foes) {
                    if (!f.dead) {
                        f.dead = true
                        score += 5
                        boom(f.x + 6, f.y + 4)
                    }
                }
                foeShots.clear()
                boss?.let { b -> b.hp -= 8 }
                shake = 0.3f
                sfx(S_BOOM)
            }
            4 -> rapid = 8f
            5 -> triple = 8f
            6 -> homing = 8f
            else -> laser = 6f
        }
    }

    private fun updateBoss(dt: Float) {
        val b = boss ?: return
        if (b.y < 14f) b.y += 30f * dt
        else {
            b.x += b.dx * dt
            if (b.x < 0f || b.x > 120f) {
                b.x = b.x.coerceIn(0f, 120f)
                b.dx = -b.dx
            }
        }
        b.fire -= dt
        if (b.fire <= 0f && b.y >= 14f) {
            val cx = b.x + 19f
            val cy = b.y + 16f
            when (bossLvl % 3) {
                0 -> {
                    foeShots += Obj(cx, cy, 70f, dx = 0f)
                    foeShots += Obj(cx, cy, 70f, dx = -25f)
                    foeShots += Obj(cx, cy, 70f, dx = 25f)
                    b.fire = maxOf(0.6f, 1.2f - bossLvl * 0.1f)
                }
                1 -> {
                    for (i in 0 until 10) {
                        val a = i * 0.628f + time
                        foeShots += Obj(cx, cy, 55f * sin(a), dx = 55f * cos(a))
                    }
                    b.fire = maxOf(1f, 1.7f - bossLvl * 0.1f)
                }
                else -> {
                    val tt = (220f - cy) / 150f
                    foeShots += Obj(cx, cy, 150f, dx = (ship + 6f - cx) / tt)
                    b.burst++
                    if (b.burst >= 8) { b.burst = 0; b.fire = 1.8f } else b.fire = 0.12f
                }
            }
        }
        for (s in shots) {
            if (!s.dead && s.x < b.x + 40 && s.x + 2 > b.x && s.y < b.y + 16 && s.y + 6 > b.y) {
                s.dead = true
                b.hp -= s.hp
                bits += Bit(s.x, s.y, Random.nextFloat() * 40 - 20, Random.nextFloat() * 40 - 20, 0.2f)
            }
        }
        if (b.hp <= 0) {
            score += 100 + bossLvl * 50
            repeat(5) { boom(b.x + Random.nextFloat() * 40, b.y + Random.nextFloat() * 16) }
            items += Obj(b.x + 10, b.y + 10, 40f, kind = 1)
            items += Obj(b.x + 22, b.y + 10, 40f, kind = 2)
            foeShots.clear()
            bossLvl++
            bombs = minOf(bombs + 1, 3)
            coins += 10
            nextBoss = score + 250
            boss = null
            shake = 0.4f
            banner = "Dereje $level"
            bannerT = 2f
            sfx(S_BOOM)
            sfx(S_LEVEL)
        }
    }

    fun update(dt: Float) {
        if (paused) return
        rest -= dt
        shake = maxOf(0f, shake - dt)
        flash = maxOf(0f, flash - dt)
        comboT -= dt
        if (comboT <= 0f) combo = 0
        muzzle = maxOf(0f, muzzle - dt)
        time += dt
        bannerT = maxOf(0f, bannerT - dt)
        bits.forEach { it.x += it.dx * dt; it.y += it.dy * dt; it.life -= dt }
        bits.removeAll { it.life <= 0 }
        stars.forEach { it.y = (it.y + it.v * dt) % 240 }
        if (!playing) return
        wait -= dt
        spawn -= dt
        twin -= dt
        rapid -= dt
        triple -= dt
        homing -= dt
        laser -= dt
        if (Random.nextInt(100) < 70) bits += Bit(ship + 5f + Random.nextFloat() * 2f, 228f, Random.nextFloat() * 8 - 4, 30f + Random.nextFloat() * 20, 0.25f, 0xFFFF9A3D, 0.25f, 1.5f)
        if (wait <= 0) {
            if (twin > 0) {
                shots += Obj(ship + 1, 214f, 180f)
                shots += Obj(ship + 9, 214f, 180f)
            } else shots += Obj(ship + 5, 214f, 180f)
            if (triple > 0) {
                shots += Obj(ship + 5, 214f, 170f, dx = -45f)
                shots += Obj(ship + 5, 214f, 170f, dx = 45f)
            }
            if (homing > 0 && Random.nextInt(100) < 40) shots += Obj(ship + 5, 214f, 120f, kind = 1, hp = 3)
            wait = if (rapid > 0) 0.12f else 0.25f
            muzzle = 0.06f
            sfx(S_SHOOT)
        }
        if (laser > 0f) {
            laserT -= dt
            if (laserT <= 0f) {
                laserT = 0.1f
                for (f in foes) if (!f.dead && f.y < 220f && f.x < ship + 8 && f.x + 12 > ship + 4) hitFoe(f, 1)
                boss?.let { b -> if (ship + 8 > b.x && ship + 4 < b.x + 40) b.hp-- }
            }
        }
        for (m in items) {
            m.y += m.v * dt
            if (!m.dead && m.x < ship + 12 && m.x + 8 > ship && m.y + 8 > 220 && m.y < 230) {
                m.dead = true
                pick(m.kind)
            }
        }
        items.removeAll { it.dead || it.y > 240 }
        if (boss == null && score >= nextBoss) {
            boss = Boss(60f, -20f, 30 + bossLvl * 15, 30 + bossLvl * 15, 35f + bossLvl * 8f, 1.5f)
            foes.clear()
            banner = "Boss geldi!"
            bannerT = 2f
            sfx(S_BOSS)
        }
        if (spawn <= 0 && boss == null) {
            val roll = Random.nextInt(100)
            val kind = when {
                score >= 180 && roll < 10 -> 6
                score >= 120 && roll < 20 -> 5
                score >= 300 && roll < 12 -> 3
                score >= 150 && roll < 28 -> 2
                score >= 100 && roll < 42 -> 4
                score >= 50 && roll < 68 -> 1
                else -> 0
            }
            val speed = (25 + minOf(score / 10f, 60f)) * dm
            val v = when (kind) {
                2 -> speed * 0.6f
                3 -> speed * 0.5f
                5 -> speed * 1.2f
                6 -> speed * 0.6f
                4 -> speed * 1.8f
                else -> speed
            }
            val pat = Random.nextInt(100)
            fun mk(x: Float, y: Float) = Obj(
                x.coerceIn(0f, 148f), y, v, kind = kind,
                hp = when (kind) { 2 -> 3; 3, 6 -> 2; else -> 1 },
                dx = if (kind == 1) 45f else 0f, t = 1f
            )
            var gap = 1f
            if (kind != 3 && kind != 2 && score >= 30 && pat < 25) {
                for (i in 0 until 5) foes += mk(8f + i * 30f, -8f)
                gap = 2f
            } else if (kind != 3 && kind != 2 && score >= 60 && pat < 50) {
                for (i in -2..2) foes += mk(74f + i * 26f, -8f - Math.abs(i) * 14f)
                gap = 2f
            } else foes += mk(Random.nextFloat() * 148, -8f)
            spawn = maxOf(0.35f, 1.1f - score / 600f) * gap / dm
        }
        for (s in shots) {
            if (s.kind == 1) {
                val tx: Float? = boss?.let { it.x + 20f }
                    ?: foes.filter { !it.dead && it.y > 0f }.maxByOrNull { it.y }?.let { it.x + 6f }
                if (tx != null) s.dx += (tx - s.x).coerceIn(-1f, 1f) * 400f * dt
                s.dx = s.dx.coerceIn(-80f, 80f)
            }
            s.y -= s.v * dt
            s.x += s.dx * dt
        }
        for (f in foes) {
            f.y += f.v * dt
            f.x += f.dx * dt
            if (f.kind == 5 && f.y > 20f && f.y < 200f) f.x += (ship - f.x).coerceIn(-1f, 1f) * 55f * dt
            if (f.x < 0 || f.x > 148) {
                f.x = f.x.coerceIn(0f, 148f)
                f.dx = -f.dx
            }
            if (f.kind == 3 && !f.dead && f.y > 0 && f.y < 150) {
                f.t -= dt
                if (f.t <= 0) {
                    foeShots += Obj(f.x + 5, f.y + 8, 60f)
                    f.t = 1.6f
                }
            }
            for (s in shots) {
                if (!f.dead && !s.dead && s.x < f.x + 12 && s.x + 2 > f.x && s.y < f.y + 8 && s.y + 6 > f.y) {
                    s.dead = true
                    hitFoe(f, s.hp)
                }
            }
            val crash = ship < f.x + 12 && ship + 12 > f.x && f.y + 8 > 220
            if (!f.dead && (crash || f.y > 232)) {
                f.dead = true
                hurt(f.x + 6, minOf(f.y + 4, 232f))
            }
        }
        foes += spawnQ
        spawnQ.clear()
        updateBoss(dt)
        for (b in foeShots) {
            b.y += b.v * dt
            b.x += b.dx * dt
            if (!b.dead && lives > 0 && b.x < ship + 12 && b.x + 3 > ship && b.y + 5 > 220 && b.y < 230) {
                b.dead = true
                hurt(b.x, 225f)
            }
        }
        foeShots.removeAll { it.dead || it.y > 240 || it.y < -10 || it.x < -4 || it.x > 164 }
        shots.removeAll { it.dead || it.y < -6 || it.x < -4 || it.x > 164 }
        foes.removeAll { it.dead }
    }
}

private fun DrawScope.px(c: Long, x: Float, y: Float, w: Float, h: Float) =
    drawRect(Color(c), Offset(x, y), Size(w, h))

private fun DrawScope.pxA(c: Long, a: Float, x: Float, y: Float, w: Float, h: Float) =
    drawRect(Color(c).copy(alpha = a), Offset(x, y), Size(w, h))

@Composable
private fun GameScreen() {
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
        }
    }
    var tick by remember { mutableLongStateOf(0L) }

    val haptic = LocalHapticFeedback.current

    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (true) withFrameNanos { now ->
            val before = game.lives
            game.update(minOf((now - last) / 1e9f, 0.05f))
            if (game.hapticOn && game.lives < before) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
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
                Column(Modifier.weight(1f)) {
                    Text("Hasap: ${game.score}   Jan: ${maxOf(game.lives, 0)}", color = Color.White)
                    Text("Dereje: ${game.level}   Rekord: ${game.best}", color = Color.White)
                    Text("Kombo x${game.mult}   Teňňe: ${game.coins}", color = Color(0xFFFFE066))
                }
                if (game.playing) {
                    TextButton(onClick = { game.bomb() }) { Text("Bomba ${game.bombs}") }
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
                                px(0xFF7EE0FF, x + 5, 218f, 2f, 3f)
                                px(0xFF7EE0FF, x + 4, 221f, 4f, 3f)
                                px(0xFFBFF3FF, x + 3, 224f, 6f, 3f)
                                px(0xFF7EE0FF, x, 227f, 12f, 3f)
                                px(0xFF3AA8D8, x, 224f, 2f, 3f)
                                px(0xFF3AA8D8, x + 10, 224f, 2f, 3f)
                                px(0xFF05061A, x + 5, 223f, 2f, 2f)
                                if (game.muzzle > 0f) {
                                    pxA(0xFFFFFFFF, 0.9f, x + 3, 212f, 6f, 6f)
                                    pxA(0xFFFFE066, 0.6f, x + 1, 214f, 10f, 4f)
                                }
                                if (game.laser > 0f) pxA(0xFF9A7CFF, 0.7f, x + 5, 0f, 2f, 218f)
                                game.shots.forEach { px(if (it.kind == 1) 0xFFFF7A3D else 0xFFFFE066, it.x, it.y, 2f, 6f) }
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
                                    px(c, f.x + 2, f.y, 8f, 2f)
                                    px(c, f.x, f.y + 2, 12f, 4f)
                                    px(0xFF05061A, f.x + 3, f.y + 3, 2f, 2f)
                                    px(0xFF05061A, f.x + 7, f.y + 3, 2f, 2f)
                                    if (f.kind == 3) px(c, f.x + 5, f.y + 6, 2f, 3f)
                                    if (f.kind == 4) px(c, f.x + 4, f.y + 6, 4f, 2f)
                                }
                                game.foeShots.forEach { px(0xFFFF4D4D, it.x, it.y, 3f, 5f) }
                                game.boss?.let { b ->
                                    px(0xFFB5179E, b.x + 8, b.y, 24f, 3f)
                                    px(0xFFB5179E, b.x, b.y + 3, 40f, 9f)
                                    px(0xFF7A0F6B, b.x + 4, b.y + 12, 8f, 4f)
                                    px(0xFF7A0F6B, b.x + 28, b.y + 12, 8f, 4f)
                                    px(0xFFFFE066, b.x + 9, b.y + 5, 4f, 3f)
                                    px(0xFFFFE066, b.x + 27, b.y + 5, 4f, 3f)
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
                    !game.started -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "Ýyldyz goragçysy", color = Color.White, textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text("Rekord: ${game.best}", color = Color(0xFFFFE066))
                        Text("Teňňe: ${game.coins}", color = Color(0xFFFFE066))
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = { game.start() }) { Text("Başla") }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = {
                            game.soundOn = !game.soundOn
                            prefs.edit().putBoolean("sound", game.soundOn).apply()
                        }) { Text(if (game.soundOn) "Ses: açyk" else "Ses: ýapyk") }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = {
                            game.diff = (game.diff + 1) % 3
                            prefs.edit().putInt("diff", game.diff).apply()
                        }) { Text("Kynlyk: " + listOf("Aňsat", "Orta", "Kyn")[game.diff]) }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = {
                            game.hapticOn = !game.hapticOn
                            prefs.edit().putBoolean("haptic", game.hapticOn).apply()
                        }) { Text(if (game.hapticOn) "Titreme: açyk" else "Titreme: ýapyk") }
                    }
                    game.lives <= 0 -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            (if (game.newRecord) "Täze rekord: ${game.best}!\n" else "") +
                                "Oýun gutardy\nHasap: ${game.score}",
                            color = Color.White, textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.titleLarge
                        )
                        if (game.rest <= 0f) {
                            Spacer(Modifier.height(16.dp))
                            Button(onClick = { game.start() }) { Text("Täzeden") }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = { game.toMenu() }) { Text("Baş menýu") }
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
                        OutlinedButton(onClick = { game.toMenu() }) { Text("Baş menýu") }
                    }
                    else -> {}
                }
            }
        }
        Text("Barmagyňy süýşür, gämi özi ot açýar", color = Color.White)
    }
}
