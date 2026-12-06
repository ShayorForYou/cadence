package com.shayor.cadence.ui.screens

import com.shayor.cadence.data.oneplus.CustomEq
import com.shayor.cadence.data.oneplus.EqPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FineTuneTest {

    private val min = CustomEq.DEFAULT_MIN
    private val max = CustomEq.DEFAULT_MAX

    @Test fun balancedStartsFlat() {
        assertEquals(List(6) { 0 }, EqPreset.Balanced.seed(min, max))
    }

    @Test fun everySeedHasOneGainPerBandWithinTheSlotRange() {
        EqPreset.entries.forEach { p ->
            val seed = p.seed(min, max)
            assertEquals("$p band count", CustomEq.DEFAULT_FREQS.size, seed.size)
            assertTrue("$p within range: $seed", seed.all { it in min..max })
        }
    }

    @Test fun seedsKeepEachPresetsCharacter() {
        val serenade = EqPreset.Serenade.seed(min, max)
        val bass = EqPreset.Bass.seed(min, max)
        // Serenade lifts the mids above the lowest band; Bass lifts the lows above the highs.
        assertTrue(serenade[3] > serenade[0])
        assertTrue(bass[0] > bass[5])
    }

    @Test fun seedsClampToANarrowerSlot() {
        assertTrue(EqPreset.Bass.seed(-3, 3).all { it in -3..3 })
    }

    @Test fun sameCurveComparesEveryBand() {
        assertTrue(sameCurve(listOf(1, 2, 3), listOf(1, 2, 3)))
        assertFalse(sameCurve(listOf(1, 2, 3), listOf(1, 2, 4)))
        assertFalse(sameCurve(listOf(1, 2), listOf(1, 2, 0)))
    }
}
