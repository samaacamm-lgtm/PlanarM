package com.example.planarm

import com.example.planarm.data.model.PlaylistDetail
import com.example.planarm.data.model.isAlbumPlaylistUrl
import com.example.planarm.data.remote.DownloaderImpl
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.util.concurrent.TimeUnit

class PlaylistDetailTest {

    @Test
    fun albumPlaylistUrl_isDetectedByOlakPrefix() {
        assertTrue(isAlbumPlaylistUrl("https://www.youtube.com/playlist?list=OLAK5uy_abcdef"))
        assertTrue(isAlbumPlaylistUrl("https://music.youtube.com/watch?v=x&list=OLAK5uy_abcdef"))
        assertFalse(isAlbumPlaylistUrl("https://www.youtube.com/playlist?list=PLabcdef"))
        assertFalse(isAlbumPlaylistUrl("https://www.youtube.com/watch?v=OLAK5uy_notalist"))
    }

    @Test
    fun playlistDetail_labelAndPagingFlags() {
        val album = PlaylistDetail(isAlbum = true)
        val playlist = PlaylistDetail(isAlbum = false, nextPage = Page("https://example.com/next"))

        assertEquals("Album", album.kindLabel)
        assertFalse(album.hasMore)
        assertEquals("Daftar Putar", playlist.kindLabel)
        assertTrue(playlist.hasMore)
    }

    /**
     * Tes langsung ke YouTube (butuh internet), sama seperti NewPipeExtractorTest.
     * Dilewati kalau pencarian tidak mengembalikan playlist.
     */
    @Test
    fun playlistInfo_loadsSongsAndNextPageFromYouTube() {
        val client = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
        NewPipe.init(DownloaderImpl(client))

        val search = ServiceList.YouTube.getSearchExtractor("lofi hip hop playlist")
        search.fetchPage()
        val playlistItem = search.initialPage.items.filterIsInstance<PlaylistInfoItem>().firstOrNull()
        assumeTrue("Pencarian tidak mengembalikan playlist", playlistItem != null)

        val info = PlaylistInfo.getInfo(ServiceList.YouTube, playlistItem!!.url)
        assertFalse("Judul playlist tidak boleh kosong", info.name.isNullOrBlank())
        val songs = info.relatedItems.filterIsInstance<StreamInfoItem>()
        assertTrue("Halaman pertama playlist tidak boleh kosong", songs.isNotEmpty())

        if (info.hasNextPage()) {
            val more = PlaylistInfo.getMoreItems(ServiceList.YouTube, playlistItem.url, info.nextPage)
            assertTrue("Halaman lanjutan harus berisi lagu", more.items.isNotEmpty())
        }
    }
}
