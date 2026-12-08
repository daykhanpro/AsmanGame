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

// ---------- Sesler ----------
const val S_SHOOT = 0
const val S_BOOM = 1
const val S_HURT = 2
const val S_POWER = 3
const val S_BOSS = 4
const val S_LEVEL = 5

object Sfx {
    const val RATE = 22050
    private var pool: SoundPool? = null
    var volume = 1f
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
        try { pool?.play(sid, volume, volume, 1, 0, 1f) } catch (e: Exception) { }
    }

    fun release() {
        try { pool?.release() } catch (e: Exception) { }
        pool = null
        ids.clear()
    }
}

