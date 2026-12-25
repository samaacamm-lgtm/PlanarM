package com.example.planarm.player

/** Hasil "Tambahkan ke Antrean". */
enum class QueueAddResult {
    /** Belum ada yang diputar, jadi lagunya langsung diputar. */
    STARTED_PLAYING,
    ADDED,
    ALREADY_QUEUED
}

object QueueInsertion {
    /**
     * Posisi untuk lagu yang ditambahkan pengguna: tepat setelah lagu yang sedang diputar, tapi
     * setelah lagu lain yang juga ditambahkan pengguna dan belum diputar, supaya urutannya sesuai
     * urutan penambahan (bukan terbalik), dan di depan lagu-lagu saran otomatis.
     */
    fun indexForNewSong(queueIds: List<String>, currentIndex: Int, userQueuedIds: Set<String>): Int {
        var index = (currentIndex + 1).coerceIn(0, queueIds.size)
        while (index < queueIds.size && queueIds[index] in userQueuedIds) index++
        return index
    }
}
