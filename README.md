<div align="center">

  <img src="app/src/main/res/drawable-nodpi/fandos_logo_glass.png" width="148" height="148" alt="Fando's Music Logo" style="border-radius: 26%" />

  <h1>Fando's Music</h1>

  <p align="center">
    <strong>A personal, rebranded, and Rust-accelerated fork of ArchiveTune for Android.</strong>
    <br />
    <em>Built with Kotlin, Jetpack Compose, Material 3 Expressive, Liquid Glass visuals, and a custom Rust native engine via Mozilla UniFFI.</em>
  </p>

  <p align="center">
    <a href="https://fandomusic.web.app"><b>Web Companion</b></a> •
    <a href="https://fandopages.web.app"><b>Developer Page</b></a> •
    <a href="#about-the-developer"><b>About Me</b></a> •
    <a href="#upstream-attribution"><b>Upstream Credit</b></a> •
    <a href="#what-was-changed"><b>Changes</b></a> •
    <a href="#rust-native-engine"><b>Rust Engine</b></a> •
    <a href="#engineering-challenges"><b>Challenges</b></a> •
    <a href="#building-from-source"><b>Build Guide</b></a>
  </p>

  <p align="center">
    <img src="https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024)-3DDC84?style=for-the-badge&logo=android&logoColor=white&labelColor=181825" alt="Android API 24+" />
    <img src="https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white&labelColor=181825" alt="Kotlin" />
    <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white&labelColor=181825" alt="Jetpack Compose" />
    <img src="https://img.shields.io/badge/Native%20Engine-Rust%20%2B%20UniFFI-DEA584?style=for-the-badge&logo=rust&logoColor=white&labelColor=181825" alt="Rust + UniFFI" />
    <img src="https://img.shields.io/badge/License-GPLv3-6366F1?style=for-the-badge&logo=gnu&logoColor=white&labelColor=181825" alt="GPLv3 License" />
  </p>

</div>

---

> [!IMPORTANT]
> **Unofficial Modified Fork & Upstream Attribution**
>
> **Fando's Music** is an independent, personal modified version based on the open-source **[ArchiveTune](https://github.com/rukamori/ArchiveTune)** project created by **[@rukamori](https://github.com/rukamori)** and the ArchiveTune contributors (modified in 2026 under the terms of the GNU GPL v3.0).
>
> - This repository is **not affiliated with, endorsed by, or supported by Rukamori or the ArchiveTune maintainers**.
> - Do **not** report bugs or request support for Fando's Music on the official ArchiveTune issue tracker, Discord, or Telegram.
> - Looking for the original official app? Please visit **[rukamori/ArchiveTune](https://github.com/rukamori/ArchiveTune)**.

---

## About the Developer

Hi! My name is **Fredericko Misael Alfando**, and you can call me **Fando**.

I am an **Informatics Engineering** student at the **Faculty of Information Technology, Satya Wacana Christian University (Universitas Kristen Satya Wacana / UKSW)** in Indonesia. Right now, I am actively learning how to build complete systems (both web platforms and mobile applications) while exploring modern interface design, native performance engineering, and software architecture.

| Detail | Info |
| :--- | :--- |
| **Full Name** | Fredericko Misael Alfando |
| **Nickname** | Fando |
| **University** | Satya Wacana Christian University (UKSW) |
| **Faculty / Major** | Faculty of Information Technology, Informatics Engineering |
| **Personal Website** | [fandopages.web.app](https://fandopages.web.app) |
| **Music Web Companion** | [fandomusic.web.app](https://fandomusic.web.app) |

---

## Upstream Attribution

Huge thanks and full respect to **[@rukamori](https://github.com/rukamori)** for building **[ArchiveTune](https://github.com/rukamori/ArchiveTune)** and releasing it under GPLv3. Starting from ArchiveTune's well-structured multi-module Kotlin + Jetpack Compose codebase allowed me to study production-scale Android audio architecture, customize the visual identity to match my own brand, integrate my web ecosystem, and experiment with migrating core processing pipelines into Rust.

This project also stands on the shoulders of the open-source projects originally credited by ArchiveTune:

- **[ArchiveTune](https://github.com/rukamori/ArchiveTune)** by **[@rukamori](https://github.com/rukamori)** (primary upstream codebase)
- **[Metrolist](https://github.com/mostafaalagamy/Metrolist)** by Mostafa Alagamy (base framework lineage)
- **[SimpMusic](https://github.com/maxrave-dev/SimpMusic)** by maxrave-dev (lyrics provider lineage)
- **[BetterLyrics](https://better-lyrics.boidu.dev/)** (word-by-word lyrics, unison, and artwork provider support)
- **[Material Color Utilities](https://github.com/material-foundation/material-color-utilities)**, **[Read You](https://github.com/Ashinch/ReadYou)**, and **[Seal](https://github.com/JunkFood02/Seal)**

---

## What Was Changed

Starting from the ArchiveTune codebase, Fando's Music introduces extensive rebranding, native engine rewrites, new social/cloud features, and UI customizations:

### 1. Complete Rebranding & Identity Overhaul
- Renamed the project, Gradle root (`FandosMusic`), Android namespace, and `applicationId` to **`com.fandos.music`** so it installs cleanly alongside other music apps without package conflicts.
- Replaced app icons, branding assets (`fandos_logo_glass`, `fandos_logo_mark`), adaptive icon pack target (`com.fandos.music.MainActivity`), deep-link callback scheme (`fandosmusic://auth-callback`), onboarding copy, and the **About** screen with Fando's developer profile and links.

### 2. Core Engine Migration to Rust (`rust/crates/*`)
- Replaced heavy CPU-bound DSP, lyrics parsing, and provider networking routines with **four dedicated Rust crates** exposed to Kotlin via **Mozilla UniFFI 0.28** and **JNA 5.16.0** (`net.java.dev.jna:jna@aar`).
- Compiled for all four Android ABIs (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`) using size-optimized release flags (`lto = "thin"`, `opt-level = "z"`, `strip = "symbols"`, `codegen-units = 1`).
- See the [Rust Native Engine](#rust-native-engine) section below for crate-by-crate details.

### 3. Fando's Music Cloud (Native Firebase Auth & Firestore REST)
- Built a lightweight, native authentication and sync layer (`com.fandos.music.auth`) connecting directly to the **Fando's Music** web backend ([fandomusic.web.app](https://fandomusic.web.app)) via Firebase Identity Toolkit, SecureToken, and Firestore REST APIs.
- Avoids bundling heavy proprietary Firebase Android SDK dependencies, keeping both `gms` and `foss` product flavors clean and functional.
- Supports deep-link mobile sign-in (`FandoGoogleAuthCallbackActivity`), cross-platform library/playlist sync, profile sync, listening statistics (`FandoListeningStatsScreen`), and shareable stat card generators (`FandoShareCardGenerators`).

### 4. Fando's Music Blend (`com.fandos.music.blend`)
- Built a Spotify-inspired **Blend** feature allowing up to **5 participants** to merge music tastes using a 6-character invite code synced over Firestore (`firestore.rules`).
- Implemented a custom `BlendEngine` featuring:
  - Normalized track and artist matching across differing YouTube Music video IDs.
  - Weighted **Cosine Similarity Taste Match Score** (55% artist overlap + 35% track overlap + 10% listening-hour vibe).
  - 3-tier fair track interleaving (**Shared Favorites**, **Bridge Tracks** from shared artists, and **Round-Robin Signatures**).
  - Deterministic daily playlist rotation (every participant gets the exact same refreshed playlist every 24 hours).
  - Procedural `BlendCoverArt` and shareable **Blend Story** insights (Shared Anthem, Shared Artists, and Listening Vibes like *Night Owl* or *Early Bird*).

### 5. Listen Together Cloud (`TogetherFirebaseOnline`)
- Extended Listen Together so users can host and join synchronized online listening sessions via **Fando's Music Cloud** (`fandomusic.web.app` / Firestore `together_rooms`), in addition to local LAN sessions.

### 6. Liquid Glass UI & Visual Polish
- Added Liquid Glass inspired translucent layers (`FloatingBarGlassBackground`, `LyricsGlassStyle`, `GlassStyleConfirmationViewModel`) powered by **Haze 2.1.0** blur/glass shaders, Material 3 Expressive shapes, and spring-based motion.

### 7. Configurable Discord Rich Presence Backend
- Added configurable self-hosted Discord OAuth / Rich Presence backend integration (`DISCORD_APPLICATION_ID`, `DISCORD_BACKEND_URL`) controllable through `local.properties` or environment variables.

---

## Rust Native Engine

The Rust workspace lives in [`rust/`](rust/) and exposes Kotlin bindings via UniFFI (`uniffi-bindgen`) into the corresponding Android/JVM modules:

| Rust Crate | Native Library (`.so`) | Bound Gradle Module(s) | Responsibility |
| :--- | :--- | :--- | :--- |
| `fandos-shazam` | `libfandos_shazam.so` | `:shazamkit` | Real-time 16kHz PCM audio fingerprinting: 2048-point FFT, Hanning windowing, peak spreading, 4-band frequency peak recognition, CRC32 checksum, and Base64 Shazam binary signature encoding. |
| `fandos-lyrics-parser` | `libfandos_lyrics_parser.so` | `:lyrics:betterlyrics` | Fast, memory-safe **TTML** (word-by-word timing, agent/duet detection, unsafe XML `DOCTYPE` rejection via `roxmltree`) and **QRC** synced lyrics parsing. |
| `fandos-lrclib` | `libfandos_lrclib.so` | `:lyrics:lrclib` | Blocking `reqwest` (`rustls-tls`) HTTP client, Levenshtein string similarity scoring, duration-delta matching, and ranked synced/plain lyrics selection for LRCLIB. |
| `fandos-net` | `libfandos_net.so` | `:core`, `:lyrics:kugou`, `:lastfm` | KuGou keyword generation, lyrics fetching/normalization, and Last.fm / Libre.fm endpoint validation, MD5 API signing, session auth, Now Playing updates, and scrobbling. |

---

## Engineering Challenges

Building and maintaining this fork came with several memorable technical hurdles:

1. **Cross-Compiling Rust for 4 Android ABIs & Wiring UniFFI + JNA**
   Integrating Rust into an already large 18-module Gradle Android project required setting up Android NDK toolchains (`cargo-ndk`), aligning `minSdk = 24` link targets, generating UniFFI Kotlin bindings per crate, and ensuring JNA loads native `.so` libraries reliably both on physical Android devices (`jna@aar`) and during local JVM unit tests (`jna.library.path`). Tuning binary size with `opt-level = "z"`, thin LTO, and symbol stripping was also essential to keep APK sizes reasonable.

2. **Porting Audio DSP & Lyrics Parsers with Exact Parity**
   Rewriting Shazam's 2048-point FFT, sliding ring buffers, peak spreading offsets, and little-endian binary header layout from Kotlin into Rust demanded strict bit-for-bit verification so generated signatures remained accepted by Shazam's recognition API. Similarly, TTML/QRC parsing needed to handle edge-case timestamps, duet vocal agents, and malformed/unsafe XML cleanly without crashing playback UI.

3. **Deep Package Refactoring Across 18+ Gradle Modules**
   Migrating from upstream namespaces to `com.fandos.music` touched Kotlin packages, Hilt dependency injection bindings, Room database schemas, XML resources, AndroidManifest placeholders, custom Gradle tasks (`GenerateIconPackTask`), and UniFFI package boundaries, all while keeping upstream GPLv3 copyright headers intact.

4. **Cross-Platform Cloud Sync Without Heavy Proprietary SDKs**
   Sharing authentication, user libraries, Blend rooms, and live Listen Together sessions between the Android app and [fandomusic.web.app](https://fandomusic.web.app) meant implementing token refresh, Firestore document serialization, deep-link OAuth callbacks, and security rules (`firestore.rules`) directly over REST so `foss` builds would not break or depend on Google Play Services.

5. **Keeping Liquid Glass UI Smooth on Real Devices**
   Stacking real-time backdrop blur (`Haze`), dynamic album-art palettes, and Compose spring animations can easily cause frame drops if recompositions are careless. Keeping UI state strictly `@Immutable`, offloading work to `drawWithCache` / `graphicsLayer`, and avoiding unnecessary invalidations were key to keeping scrolling and player transitions fluid.

---

## Tech Stack

- **Language & UI:** Kotlin `2.4.21`, Jetpack Compose, Material 3 Expressive, Haze `2.1.0` (Liquid Glass / blur), Coil 3
- **Native Engine:** Rust (2021 edition), Mozilla UniFFI `0.28`, JNA `5.16.0`, C++ / CMake (USB bit-perfect audio)
- **Audio & Playback:** AndroidX Media3 / ExoPlayer `1.11.1` (HLS, DASH, MediaSession, Android Auto, Cast)
- **Architecture & Data:** MVVM + Clean Architecture, Hilt `2.60.1`, Room `2.8.5`, DataStore, Ktor `3.6.1`, OkHttp `5.5.1`
- **Cloud Companion:** Firebase Identity Toolkit & Firestore REST APIs, custom Firestore security rules
- **Build Requirements:** JDK 21, Android Gradle Plugin `9.5.2`, Android SDK (`compileSdk = 37`, `minSdk = 24`), NDK `30.0.16248370`, Rust + `cargo-ndk`

---

## Project Structure

```text
.
├── app/                     # Main Android app (UI, Compose, Blend, Cloud Auth, Listen Together, C++ bit-perfect)
├── core/                    # Core music/network layer + UniFFI bindings (fandos_net)
├── rust/                    # Rust workspace for native engine crates
│   └── crates/
│       ├── lrclib/          # LRCLIB HTTP client & Levenshtein lyrics matcher
│       ├── lyrics_parser/   # TTML & QRC lyrics parser
│       ├── net/             # KuGou & Last.fm networking/scrobbling
│       └── shazam/          # 2048-FFT acoustic fingerprinting engine
├── lyrics/                  # Multi-provider lyrics modules (BetterLyrics, KuGou, LRCLIB, SimpMusic, etc.)
├── shazamkit/               # Music recognition Kotlin wrapper over fandos_shazam
├── lastfm/                  # Last.fm / Libre.fm scrobbling module over fandos_net
├── canvas/                  # Animated artwork / canvas module
├── spotifycore/             # Spotify playlist import support
├── modules/                 # .arch module provider support
├── morideobfuscator/        # Stream deobfuscation module
├── IconPack/                # Adaptive app icon pack assets & generator metadata
├── buildSrc/                # Custom Gradle tasks (GenerateIconPackTask)
└── firestore.rules          # Firestore security rules for Cloud Sync, Together & Blend
```

---

## Building from Source

Because prebuilt native `.so` binaries are intentionally excluded via `.gitignore` to keep this repository lightweight, you need to compile the Rust crates before building the Android APK.

### 1. Prerequisites
- **JDK 21**
- **Android Studio** with Android SDK & **NDK** installed
- **Rust toolchain** (`rustup`) and **[`cargo-ndk`](https://github.com/bbqsrc/cargo-ndk)**

Install the Android Rust targets and `cargo-ndk`:

```bash
rustup target add aarch64-linux-android armv7-linux-androideabi i686-linux-android x86_64-linux-android
cargo install cargo-ndk
```

### 2. Run Rust Unit Tests (Optional)

```bash
cd rust
cargo test
```

### 3. Build Rust Native Libraries (`.so`) into `jniLibs`

From the `rust/` directory, compile all four crates into `app/src/main/jniLibs/`:

```bash
cd rust
cargo ndk \
  -t armeabi-v7a \
  -t arm64-v8a \
  -t x86 \
  -t x86_64 \
  -o ../app/src/main/jniLibs \
  build --release \
  -p fandos-lrclib \
  -p fandos-lyrics-parser \
  -p fandos-net \
  -p fandos-shazam
```

*(If you only want to test on a modern 64-bit ARM phone, you can pass just `-t arm64-v8a` for much faster builds.)*

### 4. Configure `local.properties`

Create a `local.properties` file in the repository root (ignored by Git):

```properties
sdk.dir=/path/to/your/Android/sdk

# Optional / Cloud configuration
FIREBASE_API_KEY=
LASTFM_API_KEY=
LASTFM_SECRET=
DISCORD_APPLICATION_ID=
DISCORD_BACKEND_URL=
```

### 5. Build the Android APK

Return to the project root and run Gradle:

```bash
# Example: GMS Mobile ARM64 Debug build
./gradlew assembleGmsMobileArm64Debug

# Example: FOSS Mobile Universal Release build
./gradlew assembleFossMobileUniversalRelease
```

---

## Legal Disclaimer & License

- **Independent Third-Party Client:** Fando's Music is an independent client and is not affiliated with Google LLC, YouTube, Spotify, Shazam, or Discord. Please support artists through official platforms.
- **License:** In compliance with the upstream project, Fando's Music is licensed under the **GNU General Public License v3.0 (GPLv3)**. See [`LICENSE`](LICENSE) for the full terms.
- **Copyright Notice:**
  - Original ArchiveTune codebase: Copyright (C) Rukamori and the ArchiveTune contributors.
  - Fando's Music modifications, branding, cloud features, and Rust engine adaptations (2026): Copyright (C) Fredericko Misael Alfando (Fando).
- **Trademarks:** The **ArchiveTune** name, logo, and official branding remain the property of their respective owners and are not claimed by this fork.
