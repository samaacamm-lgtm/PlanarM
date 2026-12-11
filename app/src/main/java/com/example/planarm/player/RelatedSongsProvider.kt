package com.example.planarm.player

import com.example.planarm.ui.data.DummySong

/** Sumber lagu yang berhubungan dengan sebuah lagu, dipakai autoplay setelah antrean habis. */
fun interface RelatedSongsProvider {
    /** Daftar kandidat, paling relevan lebih dulu. Kosong kalau gagal / tidak ada. */
    suspend fun relatedTo(song: DummySong): List<DummySong>
}
