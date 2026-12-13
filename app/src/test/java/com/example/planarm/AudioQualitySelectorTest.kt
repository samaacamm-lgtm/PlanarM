package com.example.planarm

import com.example.planarm.data.preferences.AudioQuality
import com.example.planarm.player.AudioQualitySelector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AudioQualitySelectorTest {

    private val bitrates = listOf(48, 50, 70, 128, 130, 160)

    private fun pick(quality: AudioQuality, list: List<Int> = bitrates) =
        AudioQualitySelector.select(list, quality) { it }

    @Test
    fun high_picksLargestBitrate() = assertEquals(160, pick(AudioQuality.HIGH))

    @Test
    fun low_picksSmallestBitrate() = assertEquals(48, pick(AudioQuality.LOW))

    @Test
    fun medium_picksClosestTo128() = assertEquals(128, pick(AudioQuality.MEDIUM))

    @Test
    fun medium_tieGoesToTheHigherBitrate() =
        assertEquals(131, pick(AudioQuality.MEDIUM, listOf(125, 131, 64)))

    @Test
    fun unknownBitratesAreSkipped() =
        assertEquals(64, pick(AudioQuality.LOW, listOf(0, -1, 64, 160)))

    @Test
    fun allUnknownFallsBackToFirstStream() = assertEquals(0, pick(AudioQuality.HIGH, listOf(0, 0)))

    @Test
    fun emptyListReturnsNull() = assertNull(pick(AudioQuality.HIGH, emptyList()))
}
