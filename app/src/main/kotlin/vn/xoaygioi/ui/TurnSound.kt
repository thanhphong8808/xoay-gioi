package vn.xoaygioi.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Tiếng "lách cách" khi xoay một lớp, tạo bằng code (không dùng file âm thanh bên ngoài):
 * tiếng gõ nhựa ngắn = nhiễu lọc thấp tắt nhanh + một tiếng trầm rất ngắn. Có 3 biến thể để nghe tự nhiên.
 */
object TurnSound {
    private var pool: SoundPool? = null
    private val ids = IntArray(3)
    private val rnd = Random(7)

    @Synchronized fun init(context: Context) {
        if (pool != null) return
        val p = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        ).build()
        for (v in 0 until 3) {
            val f = File(context.cacheDir, "turn_click_$v.wav")
            if (!f.exists() || f.length() < 100) f.writeBytes(wav(click(v)))
            ids[v] = p.load(f.path, 1)
        }
        pool = p
    }

    fun play(volume: Float = 0.55f) {
        val p = pool ?: return
        val id = ids[rnd.nextInt(ids.size)]
        p.play(id, volume, volume, 1, 0, 0.94f + rnd.nextFloat() * 0.14f)
    }

    @Synchronized fun release() { pool?.release(); pool = null }

    private const val RATE = 44_100

    private fun click(variant: Int): ShortArray {
        val len = (RATE * 0.055).toInt()
        val noise = Random(100 + variant)
        val out = ShortArray(len)
        var lp = 0.0
        val tone = 210.0 + 45.0 * variant
        val cutoff = 0.32 + 0.06 * variant
        for (i in 0 until len) {
            val t = i.toDouble() / RATE
            lp += cutoff * (noise.nextDouble(-1.0, 1.0) - lp)          // lọc thấp một cực
            val tick = lp * exp(-t / 0.0045)                          // tiếng gõ nhựa
            val body = 0.45 * sin(2 * PI * tone * t) * exp(-t / 0.010) // tiếng trầm ngắn
            val second = if (t > 0.012) 0.35 * lp * exp(-(t - 0.012) / 0.003) else 0.0 // tiếng khớp thứ hai
            val v = (tick * 1.6 + body + second).coerceIn(-1.0, 1.0)
            out[i] = (v * 0.8 * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun wav(samples: ShortArray): ByteArray {
        val data = samples.size * 2
        val b = ByteBuffer.allocate(44 + data).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()); b.putInt(36 + data); b.put("WAVE".toByteArray())
        b.put("fmt ".toByteArray()); b.putInt(16); b.putShort(1); b.putShort(1); b.putInt(RATE); b.putInt(RATE * 2); b.putShort(2); b.putShort(16)
        b.put("data".toByteArray()); b.putInt(data)
        for (s in samples) b.putShort(s)
        return b.array()
    }
}
