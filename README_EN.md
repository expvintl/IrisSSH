# IrisSSH

[简体中文](README.md) | **English**

A modern SSH client for Android: interactive experience inspired by JuiceSSH, visuals strictly follow **Material Design 2**, and terminal color schemes are fully decoupled from the app theme. Implemented in pure Kotlin + Jetpack Compose, with data encrypted at rest using SQLCipher + Android Keystore.

## Features

- **Identities**: import passwords / private keys (OpenSSH, PEM, PKCS#8, including bcrypt-encrypted passphrases); multiple hosts can reuse the same identity; viewing saved credentials requires device lock-screen authentication; identities referenced by a host cannot be deleted.
- **Hosts**: create / edit / delete, groups, sorting by last-used time, search; supports both "SSH host" and "Local terminal" types; per-host initial command and reconnect command (e.g. `tmux attach`).
- **Jump hosts**: pick multiple hosts to form a jump chain (`local → A → B → target`), with per-hop identity and host-key verification.
- **SSH**: built on `sshlib`, supporting password / public-key authentication, PTY, window-size sync, keepalive (30s), exponential-backoff auto-reconnect; when the remote shell exits (`exit` or terminated by a signal) the session closes directly without a reconnect prompt.
- **Local terminal**: allocates a pseudo-terminal for the app-sandboxed `/system/bin/sh -i` via the JNI `localpty` library (non-root, `arm64-v8a` only), giving proper echo, prompt, and line editing; when the process ends the session closes directly.
- **Host keys**: TOFU confirmation on first connect (SHA256 fingerprint shown); key changes trigger a red warning and are blocked by default until explicitly confirmed; trusted keys can be managed in Settings.
- **Terminal**: based on `termlib` (libvterm JNI), supporting truecolor / 256 colors, wide characters, scrollback, selection & copy, URL / OSC 8 link taps, mouse reporting, bracketed paste.
- **Extra key bar**: two-row 9-key layout (`ESC / | - HOME ↑ END PGUP FN` + `TAB CTRL ALT SHIFT ← ↓ → PGDN ⌨`); tapping the terminal canvas toggles the key bar while the soft keyboard is visible; `FN` switches F1–F12; `SHIFT / CTRL / ALT` support single-tap sticky and double-tap lock, and apply to soft-keyboard input; keys support long-press auto-repeat (70 ms interval).
- **Multiple sessions**: switch / disconnect via the session tabs at the top; sessions keep running when you return to the home screen; `SessionService` foreground service (`specialUse`) reduces the chance of being killed by the system; the persistent notification offers "Disconnect / Disconnect all".
- **Terminal appearance**: 12 color schemes, 3 built-in monospace fonts (JetBrains Mono / IBM Plex Mono / Cascadia Mono), font size 5–24sp, TERM type (`xterm-256color` etc.); palette, font size, and font are configured in "Settings → Terminal appearance" and applied immediately to all active sessions; the terminal page has no top bar, leaving more room for the terminal.
- **Theme & languages**: light / dark / follow system, 10 preset accent colors + HSV picker + custom HEX accent color; supports English, 简体中文, 繁體中文, Deutsch, Français, 日本語, 한국어, Русский, following the system by default.
- **Security & privacy**: SQLCipher-encrypted database (key wrapped by Keystore), Keystore-envelope credential encryption, `allowBackup=false` with backup rules excluding all data domains, privacy mode hides host addresses and usernames, viewing credentials requires lock-screen authentication.
- **Others**: battery optimization exemption entry, keep screen on, swipe to switch home tabs and session tabs, deleting a host disconnects its sessions, third-party open-source licenses page in Settings.
- **Material 2**: pages use only `androidx.compose.material` (M2) components and the M2 theme.

**Not yet implemented**: port forwarding (local / remote / SOCKS5), SFTP, customizable key bar layout, app lock / screenshot protection, session restore after process death, hardware keyboard `Ctrl+Shift+C/V` shortcuts.

## Tech stack

| Component | Version | Notes |
|---|---|---|
| Gradle | 9.9.4 | wrapper committed with SHA-256 checksum |
| Android Gradle Plugin | 9.5.3 | built-in Kotlin support |
| Kotlin | 2.4.21 | |
| KSP | 2.3.16 | Room annotation processing |
| Compose BOM | 2026.12.00 | only `androidx.compose.material` (M2) is used |
| compileSdk / targetSdk / minSdk | 37.1 / 36 / 24 | |
| termlib | 0.4.0 | terminal (libvterm JNI) |
| sshlib | 0.6.15 | SSH, jump hosts, authentication |
| SQLCipher for Android | 4.22.0 | encrypted database |
| Room | 2.8.5 | local database |
| JDK | 21 | toolchain; Java 17 bytecode target |

## Project structure

Single Gradle module `:app`; sources live in `app/src/main/kotlin/dev/iris/ssh/`:

```
dev.iris.ssh.app                    app shell, navigation, DI wiring, ViewModel, settings store
dev.iris.ssh.core.common           shared result / error types
dev.iris.ssh.core.model            domain models
dev.iris.ssh.core.designsystem     Material 2 palette, typography, shapes, elevation
dev.iris.ssh.core.ui               shared M2 components
dev.iris.ssh.core.database         Room + SQLCipher
dev.iris.ssh.core.crypto           Keystore-envelope SecretStore, database key
dev.iris.ssh.core.ssh              sshlib adapter, jump hosts, PTY
dev.iris.ssh.core.terminal         termlib adapter, palettes, local PTY, key handling
dev.iris.ssh.core.data             Repository implementations
dev.iris.ssh.service.session       SessionManager, foreground SessionService
dev.iris.ssh.feature.*             connections / hosts / identities / settings / terminal screens
```

Native code for the local terminal lives in `app/src/main/cpp/localpty.c`; the prebuilt `app/src/main/jniLibs/arm64-v8a/liblocalpty.so` is committed. To rebuild it:

```bash
"$NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android24-clang" \
  -shared -fPIC -O2 -Wall -Wextra -Werror \
  -o app/src/main/jniLibs/arm64-v8a/liblocalpty.so app/src/main/cpp/localpty.c
```

## Building

**Prerequisites**: JDK 21, Android SDK (`platforms;android-37.1`, `build-tools;37.0.0`), with `ANDROID_HOME` set or `sdk.dir` configured in `local.properties`. The Android NDK is only needed when rebuilding `liblocalpty.so`.

```bash
# 1. Debug APK + unit tests
./gradlew assembleDebug testDebugUnitTest test

# 2. Lint
./gradlew lintDebug

# 3. Release APK (falls back to debug signing when no release keystore is configured)
./gradlew assembleRelease
```

Outputs:
- Debug: `app/build/outputs/apk/debug/app-debug.apk`
- Release: `app/build/outputs/apk/release/app-release.apk`

### Release signing

Release builds read signing configuration from environment variables:

| Environment variable | Description |
|---|---|
| `IRIS_RELEASE_KEYSTORE` | path to the keystore file |
| `IRIS_RELEASE_KEYSTORE_PASSWORD` | keystore password |
| `IRIS_RELEASE_KEY_ALIAS` | key alias |
| `IRIS_RELEASE_KEY_PASSWORD` | key password |

When `IRIS_RELEASE_KEYSTORE` is not set, the debug key is used so the APK is directly installable; configure the secrets below for real releases.

## CI / CD

Two GitHub Actions workflows are included:

- **`CI`** (`.github/workflows/ci.yml`): runs on pushes to `main`, pull requests, and manual dispatch; checks Material 2 source rules, runs `assembleDebug`, unit tests and `lintDebug`, and uploads the debug APK plus test / lint reports as workflow artifacts.
- **`Release`** (`.github/workflows/release.yml`): runs on `v*` tag pushes (e.g. `git tag v1.0.0 && git push origin v1.0.0`) or manual dispatch; builds the release APK and uploads it as an artifact; tag pushes also create a GitHub Release with the APK attached.

Optional release-signing secrets:

| Secret | Description |
|---|---|
| `RELEASE_KEYSTORE_BASE64` | base64 of the keystore (`base64 -w0 release.jks`) |
| `RELEASE_KEYSTORE_PASSWORD` | keystore password |
| `RELEASE_KEY_ALIAS` | key alias |
| `RELEASE_KEY_PASSWORD` | key password |

When `RELEASE_KEYSTORE_BASE64` is not configured, the workflow signs with the debug keystore and prints a warning.

## License

This project is licensed under the **Apache License 2.0**; see [LICENSE](LICENSE).

Third-party components and their licenses:

| Component | License |
|---|---|
| termlib | Apache-2.0 |
| libvterm | MIT |
| sshlib | Apache-2.0 |
| SQLCipher for Android | BSD-3-Clause |
| AndroidX / Jetpack Compose / Material Components | Apache-2.0 |
| Kotlin / kotlinx.coroutines | Apache-2.0 |
| Ktor | Apache-2.0 |
| Google Tink | Apache-2.0 |
| BouncyCastle | MIT |
| SLF4J | MIT |
| JetBrains Mono, IBM Plex Mono, Cascadia Code | SIL Open Font License 1.1 |

All third-party trademarks and licenses belong to their respective owners.

## Notes

- Only the `arm64-v8a` ABI is kept; 32-bit ARM and x86 / x86_64 emulators are not supported.
- This repository contains only buildable project sources and documentation; design / development process documents are not included.
