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
    /** This phone's media (A2DP) link to it is up, i.e. music from this phone plays there. */
    val media: Boolean = true,
    /**
     * This phone is streaming audio to it right now (Android's own A2DP "playing" state). With dual
     * connection, false while the earbuds are connected elsewhere means any music comes from there:
     * the earbuds themselves never say which device they're playing.
     */
    val streaming: Boolean = false,
)

enum class BtStatus { Unsupported, NeedsPermission, Off, Ready }
