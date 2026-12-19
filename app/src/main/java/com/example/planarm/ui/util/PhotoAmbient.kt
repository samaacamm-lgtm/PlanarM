package com.example.planarm.ui.util

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.planarm.ui.theme.PlanarAccent
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Dua warna untuk gradasi latar yang mengikuti warna sebuah foto:
 * [primary] di bagian atas layar, [secondary] sebagai warna peralihan di bawahnya.
 */
data class AmbientColors(val primary: Color, val secondary: Color) {
    companion object {
        /** Cadangan bila belum ada foto atau warnanya gagal diambil: oranye aksen PlanarM. */
        val Accent = AmbientColors(PlanarAccent, Color(0xFF8A3A1C))

        /** Dipakai sesaat selama foto dimuat, supaya tidak ada kilatan oranye sebelum warna foto muncul. */
        val Neutral = AmbientColors(Color(0xFF2A2D3A), Color(0xFF1A1D26))
    }
}

/**
 * Mengambil warna dominan dari [model] (URL, File, dan sebagainya; apa saja yang dimengerti Coil)
 * lalu menyetel terang-gelapnya supaya enak dipakai sebagai gradasi di atas latar gelap.
 * Mengembalikan null bila foto tidak bisa dimuat.
 */
suspend fun extractAmbientColors(context: Context, model: Any): AmbientColors? =
    withContext(Dispatchers.IO) {
        try {
            val request = ImageRequest.Builder(context)
                .data(model)
                .allowHardware(false) // Palette butuh bitmap yang bisa dibaca piksel demi piksel
                .size(128)
                .build()
            val result = context.imageLoader.execute(request)
            val bitmap = ((result as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
                ?: return@withContext null

            val palette = Palette.from(bitmap).maximumColorCount(24).generate()
            val primarySwatch = palette.vibrantSwatch
                ?: palette.lightVibrantSwatch
                ?: palette.mutedSwatch
                ?: palette.lightMutedSwatch
                ?: palette.dominantSwatch
                ?: return@withContext null
            val secondarySwatch = listOf(
                palette.mutedSwatch,
                palette.darkVibrantSwatch,
                palette.darkMutedSwatch,
                palette.dominantSwatch
            ).firstOrNull { swatch -> swatch != null && swatch.rgb != primarySwatch.rgb }

            val primary = tuneLightness(primarySwatch.rgb, minLightness = 0.36f, maxLightness = 0.62f)
            val secondary = if (secondarySwatch != null) {
                tuneLightness(secondarySwatch.rgb, minLightness = 0.20f, maxLightness = 0.42f)
            } else {
                // Foto hampir satu warna: pakai warna utama yang digelapkan.
                tuneLightness(primarySwatch.rgb, minLightness = 0.20f, maxLightness = 0.30f)
            }
            AmbientColors(primary = primary, secondary = secondary)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

private fun tuneLightness(rgb: Int, minLightness: Float, maxLightness: Float): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(rgb, hsl)
    hsl[2] = hsl[2].coerceIn(minLightness, maxLightness)
    return Color(ColorUtils.HSLToColor(hsl))
}
