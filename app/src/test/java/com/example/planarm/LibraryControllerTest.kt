package com.example.planarm

import com.example.planarm.data.local.entity.DownloadedSongEntity
import com.example.planarm.data.local.entity.LikedSongEntity
import com.example.planarm.data.local.entity.PlaylistSongEntity
import com.example.planarm.ui.main.LibraryController
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryControllerTest {

    private fun liked(id: String, at: Long) = LikedSongEntity(
        id = id, title = "Judul $id", artist = "Artis", duration = "3:00", thumbUrl = "", likedAt = at
    )

    private fun downloaded(id: String, at: Long) = DownloadedSongEntity(
        id = id, title = "Judul $id", artist = "Artis", duration = "3:00", thumbUrl = "",
        filePath = "/tmp/$id.m4a", fileSize = 1L, downloadedAt = at
    )

    private fun inPlaylist(id: String, at: Long) = PlaylistSongEntity(
        playlistId = 1L, songId = id, title = "Judul $id", artist = "Artis", duration = "3:00",
        thumbUrl = "", addedAt = at
    )

    @Test
    fun mergeRecentlyAdded_sortsNewestFirstAndDropsDuplicates() {
        val result = LibraryController.mergeRecentlyAdded(
            liked = listOf(liked("a", 100L)),
            downloaded = listOf(downloaded("b", 300L), downloaded("a", 50L)),
            inPlaylists = listOf(inPlaylist("c", 200L))
        )

        assertEquals(listOf("b", "c", "a"), result.map { it.id })
    }

    @Test
    fun mergeRecentlyAdded_respectsLimit() {
        val many = (1..20).map { liked("id$it", it.toLong()) }

        val result = LibraryController.mergeRecentlyAdded(many, emptyList(), emptyList(), limit = 5)

        assertEquals(listOf("id20", "id19", "id18", "id17", "id16"), result.map { it.id })
    }

    @Test
    fun localPlaylistUrl_isStablePerPlaylist() {
        assertEquals("planarm://playlist/7", LibraryController.localPlaylistUrl(7L))
    }
}
