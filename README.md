<div align="center">
  <img src="kosic.png" width="128" height="128" alt="Kosic App Icon" />
  <h1>Kosic</h1>
  <p><strong>A 100% offline Android music player built with Material 3 Expressive, Media3, and a native Rust audio DSP core.</strong></p>

  <p>
    <a href="https://github.com/v1slvffy/kosic/releases/latest">
      <img src="https://img.shields.io/github/v/release/v1slvffy/kosic?style=flat-square&label=Release&color=3B6EA5" alt="Latest Release" />
    </a>
    <img src="https://img.shields.io/badge/Android-9%20%E2%80%93%2017%20(API%2028%2B)-4A7C59?style=flat-square" alt="Android 9+" />
    <img src="https://img.shields.io/badge/Network-100%25%20Offline-52657A?style=flat-square" alt="100% Offline" />
    <img src="https://img.shields.io/badge/DSP-Rust%20Native%20Core-A45D3E?style=flat-square" alt="Rust DSP" />
    <a href="LICENSE">
      <img src="https://img.shields.io/badge/License-GPLv3-5F6B7A?style=flat-square" alt="GNU GPLv3" />
    </a>
  </p>
</div>

---

## About

**Kosic** is a privacy-first, open-source offline music player for Android designed for people who still own and care about their local audio library. It pairs a calm, tactile **Material 3 Expressive** interface with a **zero-allocation native Rust DSP & metadata core** (`librust_core.so`) running directly inside Media3 ExoPlayer's audio pipeline.

No `INTERNET` permission is declared anywhere in the app—your music library, playlists, listening history, equalizer curves, and smooth mix settings stay strictly on your device.

If you find Kosic useful, consider giving the repository a **Star** on GitHub!

---

## Download & Installation

1. Go to the [**Latest Release**](https://github.com/v1slvffy/kosic/releases/latest) page.
2. Download **`Kosic-v1.0.0-release.apk`** (universal build containing `arm64-v8a`, `armeabi-v7a`, and `x86_64` native libraries with 16 KB ELF page alignment).
3. Install the APK on any device running **Android 9 (API 28)** or newer.
4. Grant local audio storage permission when prompted—Kosic will scan your device immediately.

> **Reproducible Signing Note:** Release APKs are signed with the public AOSP testkey (`app/aosp-testkey.jks`) so anyone can rebuild Kosic from source and install updates directly without signature conflicts.

---

## Highlights & Features

### Material 3 Expressive Interface
- **Home Hub**: Editorial listening dashboard featuring *Top Picks*, *Recently Played*, *Newest Music*, *Made For You* smart mixes, *Albums*, and *Artists*.
- **Full Offline Library**: Browse by **Songs**, **Albums**, **Artists**, and **Folders** (2-column stacked folder deck cards) with sorting (*Title A–Z*, *Artist*, *Newest Added*, *Duration*).
- **Poweramp-Style Artwork Morph & 2×2 Collages**: Tapping an Album, Folder, Artist, or Playlist morphs its cover artwork (single cover or automatic 2×2 multi-album collage) directly into an adaptive Hero Detail Header with total duration and quick *Play / Shuffle* actions.
- **Unified Global Navigation Motion (`KosicMotion`)**: One centralized, zero-fade, opaque horizontal transition system synced with artwork morph timing across Settings, Equalizer, Albums, Folders, Artists, and Playlists.
- **Playlists & Search Song Picker**: Create, rename, reorder, and delete offline playlists alongside *Favorites*, *Most Played*, *Newest*, and *Recently Played*. Adding songs opens a full-height searchable multi-select sheet with album thumbnails, *Select All / Clear*, and batch insertion.
- **Fast Local Search**: Instant offline search across tracks, albums, and artists with persisted recent queries.
- **Unified Morphing Floating Dock**: A single GPU-layered floating bottom dock smoothly transitions between browse navigation (*Home*, *Library*, *Playlists*, *Search*) and Now Playing tools (*Speed*, *Queue*, *Sleep Timer*, *Lyrics*).
- **Fluid Select Controls**: Tap-or-scrub segmented selectors with haptic feedback across the dock, library tabs, speed presets, and settings.
- **Gesture-Driven Now Playing**:
  - Zero-delay swipe up from the Mini Player and swipe down from Now Playing.
  - Wavy seekbar, adaptive color extraction from album artwork, and synced lyrics view.
  - **Last Music Session Restore**: Remembers your last track, queue, position, shuffle, and repeat mode across app restarts.
- **Themes, Palettes & Localization**: Light / Dark / System modes, Android Dynamic Color, calm curated palettes (*Ocean Slate*, *Warm Terracotta*, *Sage Earth*), Android-style modular full-screen Settings, and an in-app **Language Switcher** (*Follow System*, *English*, *Bahasa Indonesia*).

### Native Rust Audio DSP Engine (`rust-core`)
Powered by `librust_core.so` via FFI-safe `jni 0.22.5` (`EnvUnowned` + `with_env`) processing Media3's Direct `ByteBuffer` **in-place with zero GC allocations** on the audio thread (with an automatic pure-Kotlin fallback if native libraries are absent):
- **10-Band Parametric/Graphic Equalizer**: `31 Hz` to `16 kHz` peaking biquads, Low-Shelf Bass, High-Shelf Treble, Preamp (`±12 dB`), Stereo Balance, and Soft-Clip Limiter.
- **Interactive Equalizer Studio**: Spacious cubic-Bezier frequency-response graph (tap/drag nodes directly on the graph, synced with wide vertical faders), bottom-sheet preset picker with 11 built-in presets (*Flat*, *Bass Boost*, *Treble Boost*, *Vocal*, *Rock*, *Pop*, *Jazz*, *Classical*, *Electronic*, *Acoustic*, *Loudness*) + custom user presets, and a dedicated *Tone & Dynamics* tab.
- **Hi-Res Metadata & Embedded Lyrics (`lofty 0.26.0`)**: Reads native sample rate, bit depth, and channel count for the Now Playing Hi-Res badge, and falls back to embedded tag lyrics (`USLT`/`SYLT`/`LYRICS`) when no sidecar `.lrc` file exists.

### Detailed Smooth Mix (Intro–Outro Crossfade)
Seamless track-to-track blending built on a **Dual-Symmetric ExoPlayer** architecture (`MediaSession.setPlayer` swap + unified `AudioManager` `AudioFocusRequest`) coupled with real-time Rust DSP:
- **Timing**: Quick presets (`Off`, `3s`, `5s`, `8s`, `12s`) plus a fine slider (`1–15s`).
- **4 Transition Styles**:
  - **Smooth**: Equal-power cosine/sine overlap.
  - **S-Curve**: Gradual ease-in / ease-out curve.
  - **Bass Swap**: 2nd-order Butterworth crossover handoff (`120–280 Hz`) so outgoing and incoming basslines never clash.
  - **Filter**: Resonant DJ low-pass filter sweep across the transition.
- **Curve Bias**: Shift the blend point between *Hold Outro*, *Balanced*, and *Early Intro*.
- **Smart Quiet-Tail Trim**: Uses real-time Rust RMS dBFS metering (`≤ -42 dBFS` sustained) to detect quiet outros and blend early without dead air.
- **Live Curve Preview Graph**: Visualizes the exact outgoing and incoming curves in real time inside Settings and Now Playing.

### Playback Controls & Supported Formats
- **Speed & Pitch**: Presets (`0.5×`, `0.75×`, `1×`, `1.25×`, `1.5×`, `2×`), fine speed & pitch sliders, and configurable default speed.
- **Utilities**: *Skip Silence*, *Sleep Timer* (presets or *End of Track*), *Up Next Queue* (play next, enqueue, reorder, remove), and synced `.lrc` lyrics.
- **Audio Formats**: All device-supported MediaStore / Media3 formats including **MP3, FLAC, AAC/M4A, OGG Vorbis, Opus, WAV, ALAC**, and more.

---

## Tech Stack

- **Android**: `minSdk 28` (Android 9), `targetSdk 37`, `compileSdk 37` (minor 2), JDK 17
- **UI**: Kotlin, Jetpack Compose BOM `2026.12.00`, Material 3 Expressive
- **Media**: AndroidX Media3 `1.11.1` (`media3-exoplayer`, `media3-session`)
- **Native Core**: Rust (`cdylib`, `jni 0.22.5`, `lofty 0.26.0`, `serde`, `serde_json`) compiled for `arm64-v8a`, `armeabi-v7a`, and `x86_64` with **16 KB ELF page-size alignment** for Android 15/16+ devices

---

## Building from Source

### 1. Build Native Rust Libraries (Optional — pure-Kotlin fallback works without it)

Requires Rust with Android targets (`aarch64-linux-android`, `armv7-linux-androideabi`, `x86_64-linux-android`), Android NDK, and `cargo-ndk`:

```bash
cd rust-core
cargo test
cargo ndk --platform 28 -t arm64-v8a -t armeabi-v7a -t x86_64 -o ../app/src/main/jniLibs build --release
```

### 2. Build Android APK

```bash
./gradlew :app:assembleDebug
# or minified release APK:
./gradlew :app:assembleRelease
```

### Continuous Integration
Every push to `main` automatically runs `cargo test`, builds `librust_core.so` for all three Android ABIs via `cargo-ndk`, compiles the minified Release APK, and uploads the `Kosic-Release-APK` artifact (see [`.github/workflows/build-release.yml`](.github/workflows/build-release.yml)).

---

## Project Layout

```text
app/
  proguard-rules.pro                 R8 keep rules for Media3 & Rust JNI bridges
  src/main/
    res/
      values/strings.xml             English string resources (default)
      values-in/strings.xml          Indonesian string resources
    java/com/kosic/app/
      KosicApp.kt                    Application entry point
      MainActivity.kt                Single-activity Compose host
      backend/                       Non-UI domain, persistence, DSP & playback logic
        model/                       Domain models (Track, Playlist, Equalizer, SmoothMix, Settings, Remix)
        data/                        MediaStore repository, ArtworkColorExtractor, AlbumArtLoader, LyricsLoader, LocaleManagerHelper, UserLibraryStore
        dsp/                         RustAudioBridge (JNI), KosicEqualizerProcessor, EqualizerDspMath
        scanner/                     RustMetadata (JNI bridge to lofty)
        player/                      PlaybackService, PlaybackCommands, AudioFocusController, CrossfadeScheduler, PlayerConnection, RemixDeckEngine
        state/                       KosicUiState, MainViewModel
      frontend/                      100% Jetpack Compose UI layer
        KosicRoot.kt                 Root navigation, gesture sheet, unified dock & isolated overlay host
        theme/                       KosicTheme, KosicMotion (global transitions), typography & calm palettes
        components/                  AlbumArt, CollectionCoverArt, FluidSegmentedBar, UnifiedFloatingDock, MiniPlayer, WavyProgressBar, SmoothMixPanel, SmoothMixCurveGraph, TrackRow, TrackDialogs
        screens/
          home/                      HomeScreen, HomeSections
          library/                   LibraryScreen, LibraryCollections
          playlists/                 PlaylistsScreen, PlaylistDetailView, PlaylistDialogs (Search Song Picker)
          search/                    SearchScreen
          player/                    NowPlayingScreen, NowPlayingLyricsStage, NowPlayingSheets
          equalizer/                 EqualizerScreen, EqualizerGraph, EqualizerSliders
          settings/                  SettingsScreen, SettingsSubPages, SettingsComponents
          remix/                     RemixStudioScreen (dormant)
rust-core/
  .cargo/config.toml                 16 KB ELF page-size alignment flags for 64-bit Android targets
  Cargo.toml                         Rust crate manifest (jni, lofty, serde)
  src/
    lib.rs                           Crate root & module exports (#[deny(improper_ctypes_definitions)])
    metadata.rs                      lofty metadata, hi-res properties, cover art & embedded lyrics parser
    biquad.rs                        RBJ biquad filter coefficient generators
    dsp.rs                           Zero-GC 10-band biquad EQ, tone, limiter, Bass Swap crossover, DJ Filter Sweep & RMS metering
    jni_bridge.rs                    FFI-safe JNI exports (EnvUnowned + with_env)
```

---

## Privacy

- **Zero network permissions**: `android.permission.INTERNET` is intentionally omitted from `AndroidManifest.xml`.
- All library metadata, playlists, listening history, and equalizer/mix configurations are stored locally inside the app's private storage.

---

## License

Kosic is free and open-source software licensed under the **GNU General Public License v3.0**. See [LICENSE](LICENSE) for full details.
