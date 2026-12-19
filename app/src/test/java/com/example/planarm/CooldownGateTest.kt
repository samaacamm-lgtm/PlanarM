package com.example.planarm

import com.example.planarm.player.CooldownGate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CooldownGateTest {

    private var now = 1_000L
    private val gate = CooldownGate(minIntervalMs = 60_000L, clock = { now })

    @Test
    fun pemanggilanPertama_selaluBoleh() {
        assertTrue(gate.tryEnter())
    }

    @Test
    fun pemanggilanDalamJedaMinimum_ditolak() {
        gate.tryEnter()

        now += 59_999L

        assertFalse(gate.tryEnter())
    }

    @Test
    fun setelahJedaLewat_bolehLagi_danJedaDihitungUlang() {
        gate.tryEnter()

        now += 60_000L
        assertTrue(gate.tryEnter())

        now += 30_000L
        assertFalse(gate.tryEnter())
    }

    @Test
    fun waktuMulaiDariNol_tetapBolehPadaPemanggilanPertama() {
        now = 0L

        assertTrue(gate.tryEnter())
        assertFalse(gate.tryEnter())
    }
}
