package dev.hy320.launcher.glass

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.util.Half
import java.nio.ShortBuffer

/**
 * Desfoque por caixa em 3 passadas (resultado próximo do gaussiano).
 * Roda uma única vez por papel de parede, sobre uma imagem pequena (1/8 da tela),
 * por isso é barato mesmo no processador do projetor.
 *
 * As contas e o resultado guardam frações de tom (16 bits por cor): com 8 bits,
 * o degradê lento do vidro aparecia em faixas.
 */
object BoxBlur {

    // Aviso falso do lint: os valores vão direto para uma lista de Short
    @SuppressLint("HalfFloat")
    fun blur(source: Bitmap, radius: Int, passes: Int = 3): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        val out = ShortArray(w * h * 4)
        val a = FloatArray(w * h)
        val b = FloatArray(w * h)
        for (channel in 0..2) {
            val shift = 16 - 8 * channel
            for (i in a.indices) a[i] = (pixels[i] shr shift and 0xFF) / 255f
            repeat(passes) {
                pass(a, b, w, h, radius, horizontal = true)
                pass(b, a, w, h, radius, horizontal = false)
            }
            for (i in a.indices) out[i * 4 + channel] = Half.toHalf(a[i].coerceIn(0f, 1f))
        }
        val opaque = Half.toHalf(1f)
        for (i in a.indices) out[i * 4 + 3] = opaque
        return Bitmap.createBitmap(w, h, Bitmap.Config.RGBA_F16).apply { copyPixelsFromBuffer(ShortBuffer.wrap(out)) }
    }

    /** Média móvel numa direção; as bordas repetem o último pixel. */
    private fun pass(src: FloatArray, dst: FloatArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val lines = if (horizontal) h else w
        val length = if (horizontal) w else h
        val step = if (horizontal) 1 else w
        val div = 2 * r + 1
        for (line in 0 until lines) {
            val start = if (horizontal) line * w else line
            fun at(i: Int) = src[start + i.coerceIn(0, length - 1) * step]
            var sum = 0f
            for (i in -r..r) sum += at(i)
            for (i in 0 until length) {
                dst[start + i * step] = sum / div
                sum += at(i + r + 1) - at(i - r)
            }
        }
    }
}
