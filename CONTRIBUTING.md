# Contributing to Fando's Music

Thank you for your interest in **Fando's Music**, a personal modified fork of [ArchiveTune](https://github.com/rukamori/ArchiveTune) by [@rukamori](https://github.com/rukamori).

> [!NOTE]
> This repository is an independent personal project maintained by **Fredericko Misael Alfando (Fando)**. If you want to contribute directly to the official upstream ArchiveTune app, please follow the guidelines in [rukamori/ArchiveTune](https://github.com/rukamori/ArchiveTune).

---

## Development Environment

To build and test the project locally, make sure you have:

- **Android Studio:** Ladybug or newer (supporting AGP `9.5.2`)
- **JDK:** Java 21
- **Android SDK:** `compileSdk = 37`, `minSdk = 24`, Android NDK `30.0.16248370`
- **Rust Toolchain:** `rustup` with Android targets (`aarch64-linux-android`, `armv7-linux-androideabi`, `i686-linux-android`, `x86_64-linux-android`) and `cargo-ndk`

---

## Local Setup

1. **Compile the Rust native libraries** into `app/src/main/jniLibs/`:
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

2. **Create `local.properties`** in the project root (gitignored):
   ```properties
   sdk.dir=/path/to/your/Android/sdk

   # Optional / Cloud configuration
   FIREBASE_API_KEY=
   LASTFM_API_KEY=
   LASTFM_SECRET=
   DISCORD_APPLICATION_ID=
   DISCORD_BACKEND_URL=
   ```

3. **Run checks & build**:
   ```bash
   # Rust unit tests
   cd rust && cargo test

   # Android debug APK (example: GMS Mobile ARM64)
   ./gradlew assembleGmsMobileArm64Debug

   # Unit tests
   ./gradlew testGmsMobileArm64DebugUnitTest
   ```

---

## Pull Request & Code Guidelines

- Keep upstream GPLv3 copyright and license headers intact when editing files derived from ArchiveTune.
- Do not commit secrets, keystores, `local.properties`, `rust/target/`, or compiled `.so` binaries.
- Keep pull requests focused, explain what changed and why, and verify that both Rust tests (`cargo test`) and Gradle builds succeed before opening a PR.
- Be respectful in issues and discussions.

---

## License

All contributions to this repository are licensed under the **GNU General Public License v3.0 (GPLv3)**, matching [`LICENSE`](LICENSE).
