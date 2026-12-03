# Cadence

<p align="center">
  <img src="docs/images/store/feature-graphic.png" width="720" alt="Cadence: your OnePlus Buds 4, beautifully in control" />
</p>

<p align="center">
  <a href="../../releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/ShayorForYou/cadence?label=release&color=5E9073" /></a>
  <a href="../../actions/workflows/ci.yml"><img alt="CI" src="https://github.com/ShayorForYou/cadence/actions/workflows/ci.yml/badge.svg" /></a>
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-5E9073" />
  <img alt="No internet permission" src="https://img.shields.io/badge/internet-none-5E9073" />
</p>

A calm, private companion app for **OnePlus Buds 4**. Battery, noise control, sound and touch controls in one place, without an account, ads or internet access. Your settings are saved on the earbuds themselves, so they work with any phone.

And one thing the official app can't do: **move your music between your phone and your laptop with one tap**, while the earbuds stay connected to both.

## ✨ Signature feature: one-tap device switching

<p align="center">
  <img src="docs/images/store/device-switching.png" width="820" alt="Device switching: the Audio source card before, during and after moving the music from the phone to a MacBook Air" />
</p>

With dual connection on, your Buds 4 stay connected to two devices at once, say your phone and your laptop. HeyMelody only lists them. Cadence lets you **choose which one plays**:

- **One tap, from the Home tab.** The **Audio source** card shows both devices. Tap one and the music moves there. A spinner shows while it switches, and a short notice confirms it.
- **Works mid-song.** Switching away pauses what's playing on the phone first, so nothing leaks out of its speaker. Switching back resumes it in the earbuds.
- **Nothing disconnects.** Only the phone's music link moves. Calls and Cadence's controls stay connected to both devices, and there's no re-pairing.
- **It looks after itself.** If something starts playing on the phone, or the other device leaves, the music comes back to the phone on its own, even if Android has closed Cadence.
- **No polling.** Cadence learns about devices joining and leaving from the earbuds themselves, so it costs no battery while you're not switching.

> The Buds 4 keep playing whichever device started first. When you switch back to the phone while the laptop is still playing, pause it on the laptop; Cadence reminds you.

## Screenshots

<p align="center">
  <img src="docs/images/store/01-home.png" width="190" alt="Everything at a glance: battery for each earbud and the case, and noise control" />
  <img src="docs/images/store/02-switch.png" width="190" alt="Switch devices in one tap: the Audio source card with the music moved to a MacBook Air" />
  <img src="docs/images/store/03-sound.png" width="190" alt="Shape your sound: presets and a six-band custom EQ" />
  <img src="docs/images/store/04-controls.png" width="190" alt="Every touch, your way: gestures for each earbud" />
</p>
<p align="center">
  <img src="docs/images/store/05-noise-modes.png" width="190" alt="Your noise modes: choose which modes a gesture switches between" />
  <img src="docs/images/store/06-playing.png" width="190" alt="Play, check and find: now playing, sound check and ring an earbud" />
  <img src="docs/images/store/07-settings.png" width="190" alt="Fine-tune the rest: listening settings, alert volume and appearance" />
</p>

## Tested earbuds

| Earbuds | Status | Tested on |
|---|---|---|
| **OnePlus Buds 4** | ✅ **Fully tested** | Every feature below, on real hardware |
| Other OnePlus and OPPO earbuds | ⚪ Not tested | They use a similar protocol, so some features may work, but nothing is promised |

### OnePlus Buds 4, feature by feature

| Feature | Status | Notes |
|---|:---:|---|
| ⭐ **Device switching** | ✅ | Move the music between the two connected devices with one tap; both stay connected |
| Battery: left, right and case, with charging | ✅ | Live: updates the moment anything changes |
| Noise control: ANC on, Adaptive, Transparency, ANC off | ✅ | The connect notification shows the current mode |
| EQ presets: Balanced, Serenade, Bass | ✅ | |
| Custom EQ, six bands | ✅ | Saved on the earbuds; locked until you tap Edit |
| BassWave, with depth | ✅ | |
| Touch controls for each earbud | ✅ | Tap, double-tap, triple-tap, slide, touch and hold, and call gestures |
| Switch noise mode: choose the modes | ✅ | All four, or just the ones you pick |
| Switch track on slide | ✅ | |
| Game mode | ✅ | |
| In-ear detection | ✅ | |
| Dual connection | ✅ | Lists both connected devices, live as they join and leave |
| Alert volume | ✅ | The earbuds can't report it, so Cadence shows the level you last set |
| Find my earbuds: ring left or right | ✅ | |
| Sound check: a chime in each ear | ✅ | |
| Now playing: artwork, title, play, pause, skip | ✅ | Needs Notification access, which you grant |
| Firmware version | ✅ | |
| High-quality audio (LHDC) | ⚠️ | Works only with phones that support LHDC (OnePlus, OPPO, some Xiaomi). On other phones the earbuds refuse it, and Cadence says so |

## Features

**⭐ Device switching**
- See both devices your earbuds are connected to, and choose which one plays with one tap.
- Works while music is playing; calls stay connected to both; no re-pairing.
- Brings the music back to the phone by itself when something plays there or the other device leaves.

**At a glance**
- Battery for each earbud and the case, with a charging indicator.
- Noise control with one tap: ANC on, Adaptive, Transparency or ANC off.
- A short summary notification when the earbuds connect, with battery and the current noise mode. It tidies itself away after a few seconds.

**Sound**
- Balanced, Serenade and Bass presets.
- A six-band custom EQ you shape by dragging points on a curve. Saved on the earbuds, with your own named sounds to switch between. The editor stays locked until you tap **Edit**, so scrolling past it can never change your sound.
- BassWave, with how deep it goes.
- Game mode, high-quality audio (LHDC), in-ear detection and dual connection.

**Controls**
- Choose what each gesture does on each earbud: tap, double-tap, triple-tap, slide and touch and hold, plus answer, end and decline during calls.
- **Switch noise mode** cycles through all four modes, or only the ones you pick.
- **Switch track** on slide skips between tracks; **Volume control** changes the volume.

**And**
- Now playing with artwork, play, pause and skip (with Notification access).
- Ring an earbud to find it, and a sound check that plays a chime in each ear.
- Alert volume for the earbuds' own sounds.
- Light, dark or Auto theme, six accent colours or any colour you like.
- Quiet notices in the app's own colours, which you can tap away.

## Privacy

Cadence has **no internet permission**: nothing leaves your phone. Bluetooth is used only to talk to your earbuds, and Bluetooth scanning is declared as never used for location. Notification access is optional and used only to show the song that's playing.

## Download

Get the latest APK from [Releases](../../releases/latest). Requires Android 8.0 or newer.

> The earbuds allow one app to control them at a time. Cadence lets go of the connection whenever it leaves the screen, so it and HeyMelody don't block each other.

## Building

Open the project in Android Studio, or run:

```sh
./gradlew assembleDebug          # debug build
./gradlew testDebugUnitTest      # unit tests
```

A local `assembleRelease` is signed with the debug key so it installs for testing. Published releases are built and signed by CI.

## Releases

Releases are built by GitHub Actions when a version tag is pushed:

1. Set `versionName` (and bump `versionCode`) in [`app/build.gradle.kts`](app/build.gradle.kts).
2. Write the release notes in `.github/release-notes/v<version>.md`.
3. Commit and push to `main`, then tag and push the tag: `git tag v1.1.0 && git push origin v1.1.0`.

The [release workflow](.github/workflows/release.yml) checks that the tag matches `versionName`, runs the unit tests and lint, builds a signed APK, checks that it isn't debug-signed, and publishes a GitHub release with `cadence-v<version>.apk` and its SHA-256. Every push to `main` and every pull request runs the [CI workflow](.github/workflows/ci.yml): tests, lint and a debug build.

Signing uses four repository secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`.

### Store assets

[`docs/images/store`](docs/images/store) has the captioned screenshots (1080×1920), the feature graphic (1024×500) and the device switching banner. The plain screenshots they're made from are in [`screens/`](docs/images/store/screens). [`tools/store_images.py`](tools/store_images.py) rebuilds them all. The device switching shots come from a debug build's demo mode (`adb shell am start -n com.shayor.cadence/.MainActivity --ez demo true`), where switching is simulated.

## Credits

- The Buds 4 control protocol follows the MIT-licensed reverse-engineering notes in [OP-Buds-4-PC-Controls](https://github.com/Megalodon-sharky/OP-Buds-4-PC-Controls); Cadence is an independent Kotlin implementation.
- [Manrope](https://github.com/sharanda/manrope) typeface, under the SIL Open Font License ([`licenses/Manrope-OFL.txt`](licenses/Manrope-OFL.txt)).

Cadence is an independent project, not affiliated with or endorsed by OnePlus or OPPO. OnePlus and OnePlus Buds are trademarks of their owners.
