package com.example.planarm.ui.data

import com.example.planarm.recommendation.TrackLike
import androidx.compose.ui.graphics.Color
import com.example.planarm.ui.theme.CoverAmber
import com.example.planarm.ui.theme.CoverBlue
import com.example.planarm.ui.theme.CoverBrown
import com.example.planarm.ui.theme.CoverGreen
import com.example.planarm.ui.theme.CoverPurple
import com.example.planarm.ui.theme.GenreAkustik
import com.example.planarm.ui.theme.GenreElektronik
import com.example.planarm.ui.theme.GenreIndie
import com.example.planarm.ui.theme.GenreInstrumental
import com.example.planarm.ui.theme.GenrePop
import com.example.planarm.ui.theme.GenreSantai

data class DummySong(
    override val id: String,
    override val title: String,
    override val artist: String,
    val duration: String,
    val coverColor: Color,
    val thumbUrl: String? = null,
    val streamUrl: String? = null,
    val uploaderUrl: String? = null,
    val serviceId: Int = 0
) : TrackLike

data class GenreTile(
    val id: String,
    val name: String,
    val color: Color
)

object DummyData {
    val recentlyPlayed = listOf(
        DummySong("1", "Judul Lagu", "Nama Artis", "3:42", CoverBlue),
        DummySong("2", "Judul Lagu", "Nama Artis", "3:42", CoverBrown),
        DummySong("3", "Judul Lagu", "Nama Artis", "3:42", CoverGreen)
    )

    val recommendations = listOf(
        DummySong("4", "Judul Lagu", "Nama Artis", "3:42", CoverPurple),
        DummySong("5", "Judul Lagu", "Nama Artis", "3:42", CoverGreen),
        DummySong("6", "Judul Lagu", "Nama Artis", "3:42", CoverAmber)
    )

    val currentPlaying = DummySong("3", "Judul Lagu", "Nama Artis", "3:42", CoverGreen)

    val genres = listOf(
        GenreTile("g1", "Pop", GenrePop),
        GenreTile("g2", "Santai", GenreSantai),
        GenreTile("g3", "Akustik", GenreAkustik),
        GenreTile("g4", "Elektronik", GenreElektronik),
        GenreTile("g5", "Indie", GenreIndie),
        GenreTile("g6", "Instrumental", GenreInstrumental)
    )

    val recentSearches = listOf(
        "Judul Lagu — Nama Artis",
        "Judul Lagu — Nama Artis"
    )

    val categories = listOf("Semua", "Santai", "Fokus", "Olahraga")
}
