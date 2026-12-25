package com.example.planarm

import com.example.planarm.player.QueueInsertion
import org.junit.Assert.assertEquals
import org.junit.Test

class QueueInsertionTest {

    private val queue = listOf("a", "b", "c", "d")

    @Test
    fun laguBaru_masukTepatSetelahLaguYangSedangDiputar() {
        assertEquals(2, QueueInsertion.indexForNewSong(queue, currentIndex = 1, userQueuedIds = emptySet()))
    }

    @Test
    fun laguBaru_masukSetelahLaguTambahanPenggunaYangBelumDiputar() {
        // "b" dan "c" ditambahkan pengguna dan belum diputar: lagu baru menyusul setelahnya (urutan FIFO).
        assertEquals(3, QueueInsertion.indexForNewSong(queue, currentIndex = 0, userQueuedIds = setOf("b", "c")))
    }

    @Test
    fun laguTambahanYangSudahDilewati_tidakMemengaruhiPosisi() {
        // "a" ditambahkan pengguna tapi sudah diputar (di belakang posisi sekarang).
        assertEquals(2, QueueInsertion.indexForNewSong(queue, currentIndex = 1, userQueuedIds = setOf("a")))
    }

    @Test
    fun laguSaranOtomatisTidakDilangkahi() {
        assertEquals(1, QueueInsertion.indexForNewSong(queue, currentIndex = 0, userQueuedIds = setOf("c")))
    }

    @Test
    fun diAkhirAntrean_masukDiPalingAkhir() {
        assertEquals(4, QueueInsertion.indexForNewSong(queue, currentIndex = 3, userQueuedIds = emptySet()))
    }

    @Test
    fun indeksTidakValid_tetapAman() {
        assertEquals(0, QueueInsertion.indexForNewSong(emptyList(), currentIndex = -1, userQueuedIds = emptySet()))
        assertEquals(4, QueueInsertion.indexForNewSong(queue, currentIndex = 99, userQueuedIds = emptySet()))
    }
}
