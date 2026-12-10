package com.example.planarm

import com.example.planarm.ui.util.ThumbnailUrls
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThumbnailUrlsTest {

    @Test
    fun googleImage_isUpscaledAndKeepsOriginalAsFallback() {
        val original = "https://lh3.googleusercontent.com/AbCdEf123=w120-h120-l90-rj"

        val result = ThumbnailUrls.candidates(original)

        assertEquals(
            listOf("https://lh3.googleusercontent.com/AbCdEf123=w1080-h1080-l90-rj", original),
            result
        )
    }

    @Test
    fun youtubeVideoThumbnail_triesMaxresThenSdThenOriginal() {
        val original = "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg?sqp=abc&rs=def"

        val result = ThumbnailUrls.candidates(original)

        assertEquals(
            listOf(
                "https://i.ytimg.com/vi/dQw4w9WgXcQ/maxresdefault.jpg",
                "https://i.ytimg.com/vi/dQw4w9WgXcQ/sddefault.jpg",
                original
            ),
            result
        )
    }

    @Test
    fun unknownOrBlankUrls_areNotRewritten() {
        assertEquals(listOf("https://example.com/cover.png"), ThumbnailUrls.candidates("https://example.com/cover.png"))
        assertTrue(ThumbnailUrls.candidates(null).isEmpty())
        assertTrue(ThumbnailUrls.candidates("  ").isEmpty())
    }
}
