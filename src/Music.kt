package tm.yyldyz.game

import android.content.Context
import android.media.MediaPlayer
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

object Music {
    private var player: MediaPlayer? = null

    private fun make(f: File) {
        val rate = 22050
        val step = rate / 4
        val a = intArrayOf(0, 7, 12, 19, 12, 7, 12, 7)
        val c = intArrayOf(12, 19, 24, 19, 17, 19, 12, 7)
        val notes = intArrayOf(57, 53, 48, 55, 50, 57, 53, 52).flatMap { r -> (a + c).map { r + it - 0 } }.toIntArray()
        val n = notes.size * step
        val b = ByteBuffer.allocate(44 + n * 2).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + n * 2).put("WAVEfmt ".toByteArray())
        b.putInt(16).putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16)
        b.put("data".toByteArray()).putInt(n * 2)
        for (i in 0 until n) {
            val hz = 440.0 * Math.pow(2.0, (notes[i / step] - 69) / 12.0)
            val fade = 1.0 - (i % step).toDouble() / step
            b.putShort((sin(2 * PI * hz * (i % step) / rate) * fade * 5000).toInt().toShort())
        }
        f.writeBytes(b.array())
    }

    fun play(ctx: Context) {
        try {
            if (player == null) {
                val f = File(ctx.cacheDir, "music.wav")
                make(f)
                player = MediaPlayer().apply { setDataSource(f.absolutePath); isLooping = true; prepare() }
            }
            player?.start()
        } catch (e: Exception) { }
    }

    fun stop() { player?.let { if (it.isPlaying) it.pause() } }
}
