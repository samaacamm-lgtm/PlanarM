package com.example.planarm.recommendation

/** Data minimum sebuah lagu yang dibutuhkan mesin rekomendasi (tidak bergantung pada Android). */
interface TrackLike {
    val id: String
    val title: String
    val artist: String
}
