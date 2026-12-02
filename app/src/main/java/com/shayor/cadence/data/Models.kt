package com.shayor.cadence.data

enum class DeviceKind { Earbuds, Headphones, Speaker, Car, Other }

/** Declared in rank order, so the strongest state across profiles is simply the highest ordinal. */
enum class LinkState {
    Disconnected, Disconnecting, Connecting, Connected;

    val isTransitional: Boolean get() = this == Connecting || this == Disconnecting
}

data class AudioDevice(
    val address: String,
    val name: String,
    val kind: DeviceKind,
    val link: LinkState,
    /** 0..100, or null when the device doesn't report it (or isn't connected). */
    val battery: Int?,
    /** OnePlus Buds 4: speaks the vendor control protocol (per-bud battery, ANC, EQ, find). */
    val onePlus: Boolean = false,
)

enum class BtStatus { Unsupported, NeedsPermission, Off, Ready }
