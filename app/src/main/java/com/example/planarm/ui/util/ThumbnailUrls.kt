package com.example.planarm.ui.util

/**
 * NewPipe hanya memberi thumbnail kecil (mis. 336x188 atau `=w120-h120`). Untuk sampul besar
 * (pemutar, header album) fungsi ini menyusun daftar URL kandidat dari yang paling tajam ke
 * URL aslinya, supaya gambar tidak terlihat pecah saat dibentangkan.
 */
object ThumbnailUrls {

    // Gambar Google (sampul album YouTube Music, avatar kanal): ukuran ada di akhiran "=w120-h120-..."
    private val googleSizeSuffix = Regex("=(?:w\\d+-h\\d+|s\\d+)[^/?#=]*$")

    // Thumbnail video: https://i.ytimg.com/vi/<id>/hqdefault.jpg?sqp=...
    private val ytimgVideoThumb =
        Regex("^(https?://i\\d*\\.ytimg\\.com)/vi(?:_webp)?/([A-Za-z0-9_-]{11})/[^/?#]+")

    /** Kandidat URL, paling tajam lebih dulu; URL asli selalu ada di urutan terakhir. */
    fun candidates(url: String?): List<String> {
        if (url.isNullOrBlank()) return emptyList()

        val result = mutableListOf<String>()

        val isGoogleImage = url.contains("googleusercontent.com") || url.contains("ggpht.com")
        if (isGoogleImage && googleSizeSuffix.containsMatchIn(url)) {
            result += googleSizeSuffix.replace(url, "=w1080-h1080-l90-rj")
        }

        ytimgVideoThumb.find(url)?.let { match ->
            val base = "${match.groupValues[1]}/vi/${match.groupValues[2]}"
            result += "$base/maxresdefault.jpg"
            result += "$base/sddefault.jpg"
        }

        result += url
        return result.distinct()
    }
}
