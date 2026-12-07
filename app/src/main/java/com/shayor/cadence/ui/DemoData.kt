package com.shayor.cadence.ui

import com.shayor.cadence.data.AudioDevice
import com.shayor.cadence.data.DeviceKind
import com.shayor.cadence.data.LinkState
import com.shayor.cadence.data.oneplus.BassWave
import com.shayor.cadence.data.oneplus.ControlLink
import com.shayor.cadence.data.oneplus.EqPreset
import com.shayor.cadence.data.oneplus.Feature
import com.shayor.cadence.data.oneplus.CustomEq
import com.shayor.cadence.data.oneplus.TouchBinding
import com.shayor.cadence.data.oneplus.Level
import com.shayor.cadence.data.oneplus.NoiseMode
import com.shayor.cadence.data.oneplus.OnePlusState
import com.shayor.cadence.data.oneplus.Pod
import com.shayor.cadence.data.oneplus.BudsLink

/** Sample state for debug builds, so the full design can be reviewed without real earbuds. */
internal object DemoData {
    val devices = listOf(
        AudioDevice("00:11:22:33:44:01", "OnePlus Buds 4", DeviceKind.Earbuds, LinkState.Connected, 82, onePlus = true),
        AudioDevice("00:11:22:33:44:02", "Living Room", DeviceKind.Speaker, LinkState.Disconnected, null),
        AudioDevice("00:11:22:33:44:03", "Studio Headphones", DeviceKind.Headphones, LinkState.Disconnected, null),
    )

    val onePlus = OnePlusState(
        link = ControlLink.Ready,
        battery = mapOf(Pod.Left to Level(84, false), Pod.Right to Level(79, false), Pod.Case to Level(56, true)),
        // Both out of the case and not worn, so the find tiles show ready to ring.
        wear = mapOf(Pod.Left to 0x05, Pod.Right to 0x05),
        noise = NoiseMode.Adaptive,
        links = listOf(
            BudsLink("00:11:22:33:44:10", "Pixel 9", 0x09, here = true),
            BudsLink("00:11:22:33:44:11", "MacBook Air", 0x18, here = false),
        ),
        noiseCycle = setOf(NoiseMode.Cancelling, NoiseMode.Transparency, NoiseMode.Off),
        eq = EqPreset.Balanced,
        bass = BassWave(-5, 5, 2),
        switches = mapOf(
            Feature.InEarDetection to true, Feature.GameMode to false, Feature.DualConnection to true,
            Feature.HighQuality to false, Feature.BassWave to true,
        ),
        touch = listOf(1, 2).flatMap { side ->
            listOf(
                TouchBinding(side, 1, 0x01, 0x01),
                TouchBinding(side, 1, 0x02, if (side == 1) 0x05 else 0x06),
                TouchBinding(side, 1, 0x03, 0x03),
                TouchBinding(side, 1, 0x04, 0x08),
                TouchBinding(side, 1, 0x05, 0x07),
                TouchBinding(side, 6, 0x02, 0x1D),
                TouchBinding(side, 6, 0x06, 0x1C),
            )
        },
        firmware = "138",
        promptVolume = 6,
        customEqs = listOf(
            CustomEq(4, "Custom1", -6, 6, false, CustomEq.DEFAULT_FREQS, listOf(3, 2, 0, -1, 1, 2)),
            CustomEq(5, "Custom1", -6, 6, false, CustomEq.DEFAULT_FREQS, listOf(5, 3, 0, 0, 1, 1)),
        ),
    )
}
