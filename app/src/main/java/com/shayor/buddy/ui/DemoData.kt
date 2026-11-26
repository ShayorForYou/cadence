package com.shayor.buddy.ui

import com.shayor.buddy.data.AudioDevice
import com.shayor.buddy.data.DeviceKind
import com.shayor.buddy.data.LinkState
import com.shayor.buddy.data.oneplus.BassWave
import com.shayor.buddy.data.oneplus.ControlLink
import com.shayor.buddy.data.oneplus.EqPreset
import com.shayor.buddy.data.oneplus.Level
import com.shayor.buddy.data.oneplus.NoiseMode
import com.shayor.buddy.data.oneplus.OnePlusState
import com.shayor.buddy.data.oneplus.Pod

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
        wear = mapOf(Pod.Left to 0x07, Pod.Right to 0x07),
        noise = NoiseMode.Adaptive,
        eq = EqPreset.Balanced,
        bass = BassWave(-5, 5, 2),
        bassWaveOn = true,
    )
}
