package com.example.planarm

import com.example.planarm.data.remote.DownloaderImpl
import com.example.planarm.player.AudioStreamResolverImpl
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.util.concurrent.TimeUnit

class NewPipeExtractorTest {

    @Test
    fun searchAndResolveStream_withNewPipeExtractor() = runBlocking {
        val client = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
        NewPipe.init(DownloaderImpl(client))

        val extractor = ServiceList.YouTube.getSearchExtractor("lofi")
        extractor.fetchPage()

        val items = extractor.initialPage.items.filterIsInstance<StreamInfoItem>()
        assertTrue("Hasil pencarian YouTube tidak boleh kosong", items.isNotEmpty())

        val first = items.first()
        assertFalse("Judul lagu tidak boleh kosong", first.name.isNullOrBlank())
        assertTrue("URL video harus valid", first.url.startsWith("https://"))

        val resolver = AudioStreamResolverImpl()
        val audioUrl = resolver.getAudioUrl(first.url)
        assertTrue("Audio URL harus valid (https://...)", audioUrl.startsWith("https://"))

        // Verify ChannelInfo & ChannelTabInfo extraction for Artist Profile
        val channelUrl = first.uploaderUrl
        if (!channelUrl.isNullOrBlank()) {
            val channelInfo = ChannelInfo.getInfo(ServiceList.YouTube, channelUrl)
            assertFalse("Nama channel tidak boleh kosong", channelInfo.name.isNullOrBlank())
            val firstTab = channelInfo.tabs.firstOrNull()
            if (firstTab != null) {
                val tabInfo = ChannelTabInfo.getInfo(ServiceList.YouTube, firstTab)
                assertTrue("Tab channel harus dapat diambil", tabInfo.relatedItems != null)
            }
        }
    }
}
