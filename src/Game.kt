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

// ---------- Oyun ----------
class Obj(
    var x: Float, var y: Float, val v: Float, var dead: Boolean = false,
    val kind: Int = 0, var hp: Int = 1, var dx: Float = 0f, var t: Float = 0f
)

class Boss(var x: Float, var y: Float, val maxHp: Int, var hp: Int, var dx: Float, var fire: Float) { var burst = 0 }
class Star(val x: Float, var y: Float, val v: Float, val size: Float, val alpha: Float)
class Bit(var x: Float, var y: Float, val dx: Float, val dy: Float, var life: Float,
                  val color: Long = 0xFFFFB347, val maxLife: Float = life, val size: Float = 2f)

val BG = longArrayOf(0xFF05061A, 0xFF12062A, 0xFF04201A, 0xFF2A0A0A, 0xFF0A1A33)
val STAR = longArrayOf(0xFF6D73B8, 0xFFB88DFF, 0xFF6FD8B0, 0xFFFF9A7A, 0xFF7EC8FF)

class Game {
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
    var onEnd: (Int) -> Unit = {}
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

    private var startBest = 0

    fun start() {
        startBest = best
        ship = 74f; score = 0; lives = when (diff) { 0 -> 4; 2 -> 2; else -> 3 } + extraLife; bombs = 1 + extraBomb; combo = 0; comboT = 0f; triple = 0f; homing = 0f; laser = 0f; wait = 0f; spawn = 1f; rest = 0f
        shots.clear(); foes.clear(); bits.clear(); items.clear(); foeShots.clear()
        twin = 0f; rapid = 0f; shield = false; shake = 0f; flash = 0f; muzzle = 0f
        boss = null; bossLvl = 0; nextBoss = 200; newRecord = false
        paused = false; started = true
        banner = "Dereje 1"; bannerT = 1.5f
    }

    var extraLife = 0
    var extraBomb = 0
    var bonus = 1f
    fun save() {
        onCoins(coins)
        if (score > best) { best = score; onBest(best) }
    }

    fun toMenu() {
        if (started && lives > 0 && score > 0) onEnd(score)
        onCoins(coins)
        if (score > best) { best = score; onBest(best) }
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
        if (lives <= 0) return
        if (shield) shield = false else lives--
        combo = 0
        shake = 0.3f
        flash = 0.35f
        boom(x, y)
        sfx(S_HURT)
        if (lives <= 0) {
            rest = 1f
            if (score > startBest) newRecord = true
            save()
            onEnd(score)
        }
    }

    private fun pick(kind: Int) {
        sfx(S_POWER)
        when (kind) {
            0 -> twin = 8f * bonus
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
            4 -> rapid = 8f * bonus
            5 -> triple = 8f * bonus
            6 -> homing = 8f * bonus
            else -> laser = 6f * bonus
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
            when (bossLvl % 5) {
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
                2 -> {
                    val tt = (220f - cy) / 150f
                    foeShots += Obj(cx, cy, 150f, dx = (ship + 6f - cx) / tt)
                    b.burst++
                    if (b.burst >= 8) { b.burst = 0; b.fire = 1.8f } else b.fire = 0.12f
                }
                3 -> {
                    val gap = Random.nextInt(9)
                    for (i in 0 until 10) if (i != gap && i != gap + 1) foeShots += Obj(4f + i * 16f, cy, 55f)
                    b.fire = 1.6f
                }
                else -> {
                    for (k in 0..1) {
                        val a = time * 4f + k * 3.14f
                        foeShots += Obj(cx, cy, 60f * sin(a), dx = 60f * cos(a))
                    }
                    b.fire = 0.14f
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
                score >= 300 && roll < 28 -> 3
                score >= 150 && roll < 36 -> 2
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

