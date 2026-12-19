<div align="center">

<br/>
<br/>

<img src="Logo.svg" alt="Glass Music app icon" width="200" />

# Glass Music

### Aesthetic YouTube Music Client

<br/>

[![Latest release](https://img.shields.io/github/v/release/ThomasArya/GlassMusic?style=for-the-badge&labelColor=0d1117)](https://github.com/ThomasArya/GlassMusic/releases)
[![License](https://img.shields.io/github/license/ThomasArya/GlassMusic?style=for-the-badge&labelColor=0d1117)](https://github.com/ThomasArya/GlassMusic/blob/main/LICENSE)
[![Downloads](https://img.shields.io/github/downloads/ThomasArya/GlassMusic/total?style=for-the-badge&labelColor=0d1117)](https://github.com/ThomasArya/GlassMusic/releases)

<br/>

[**Download**](#download) · [**Features**](#features) · [**Build from source**](#build-from-source) · [**Contributing**](#contributing) · [**Disclaimer**](#disclaimer)

</div>

> [!IMPORTANT]
> Glass Music is not affiliated with, endorsed by, or connected to YouTube or Google in any way. Use it at your own discretion.

---

<div align="center">

<img src="Banner.svg" alt="Glass Music banner" width="100%" />

<h1><a id="features"></a>Features</h1>

<table>
  <tr>
    <td width="50%" valign="top">

#### Playback
- **Search, browse and play** anything available on YouTube Music.
- **Hi-Res lossless audio** — FLAC/ALAC from a configured module source, with YouTube Music as fallback.
- **Gapless playback with true crossfade**, adjustable 0–12s.
- **Automix [Beta]** — DJ-style transitions with beat-matching and tempo-stretching.
- **Offline downloads** — save tracks with embedded metadata.
- **Local music library** integration.
- **Background playback** via a proper foreground media session.
- **Apple-like lyrics animation** — credit to [binimum](https://github.com/binimum/am-lyrics).

#### Connectivity & Accounts
- **Sign in with your Google account** for personalized content.
- **Spotify integration** — connect your account to play your playlists and Liked Songs.
- **Discord Rich Presence** — in-app login, live track/artist/album and progress.
- **Scrobbling** to Last.fm and ListenBrainz.
- **Listen Together** — share a party code and keep playback in sync across devices, with chat and reactions.
- **Pluggable sources** — add, edit, test and health-check module sources.
- **Proxy support** — HTTP and SOCKS5 proxies with optional authentication, plus per-source overrides. [Details](docs/PROXY.md).

    </td>
    <td width="50%" valign="top">

#### Experience
- **Animated album canvas** — motion artwork on the now-playing screen.
- **Word-synced lyrics** — word/syllable-level highlighting from multiple sources.
- **Lyrics translation** — translate the current song's lyrics without losing timing. [Details](docs/LYRICS_TRANSLATION.md).
- **Lyrics providers** — credit to [lrc.red](https://lrc.red), [BiniLyrics](https://github.com/binimum), [BetterLyrics](https://github.com/better-lyrics/better-lyrics), [LyricsPlus](https://github.com/ibratabian17/YouLyPlus), [SimpMusic](https://github.com/maxrave-dev/SimpMusic), [Unison](https://unison.boidu.dev), [Megalobiz](https://www.megalobiz.com), [KuGou](https://www.kugou.com), [LRCLIB](https://lrclib.net) and [Genius](https://genius.com).
- **Dynamic, artwork-driven theming** — Material palette extracted from album art.
- **Frosted-glass UI** — Telegram-style translucent bars via Haze, Material 3 theming.
- **Android TV and Wear OS apps** — big-screen and watch companions built from the same core.

#### Controls & Tweaks
- **Per-network audio quality** — separate quality ceilings for Wi-Fi and mobile data.
- **Playback speed control** (0.5×–2.0×) and **skip silence**.
- **Sleep timer** — fixed presets or "stop after this track".
- **System equalizer** integration.
- **Bit-perfect USB exclusive output** — sends lossless tracks to a USB DAC unchanged, at each track's own rate and bit depth. Thanks to [Mornye](https://github.com/mornyeapp/Mornye) for the reference.
- **Stats for nerds** — codec, bit depth, sample rate, and more on the now-playing screen.

    </td>
  </tr>
</table>

</div>

---

<div align="center">

<h1><a id="download"></a>Download</h1>

Grab the latest APK from the [Releases](https://github.com/ThomasArya/GlassMusic/releases) page. If no release has been published yet, you can download a build from the [Actions](https://github.com/ThomasArya/GlassMusic/actions) tab:

- **Check** → `mymusic-dev-debug` (Glass Music Dev, debug-signed, installs beside the main app)
- **Android Release APK** → `mymusic-prod-release-signed` (or `mymusic-prod-debug-signed` when release keystore secrets are not configured)

Sideloading requires enabling "Install unknown apps" for whichever app you download it with.

</div>

---

<div align="center">

<h1><a id="build-from-source"></a>Build from source</h1>

</div>

Requirements:

- **JDK 17**
- **Android SDK** (`compileSdk = 37`, `targetSdk = 36`, `minSdk = 26`)
- **Android NDK + CMake 3.22.1+** for the native audio DSP components
- **Go 1.22+** only if you also want to run the Listen Together backend

```bash
# dev build, installs beside the main app
./gradlew assembleDevDebug

# phone release (unsigned unless keystore.properties is configured)
./gradlew assembleProdRelease

# TV and Wear OS dev builds
./gradlew :tv:assembleDevDebug :wearos:assembleDevDebug
```

Release signing reads `keystore.properties` from the repo root; see [`keystore.properties.example`](keystore.properties.example). Optional secrets such as `LASTFM_API_KEY`, `LASTFM_SECRET`, `LISTEN_TOGETHER_SERVER` and `ADDON_AUTH_SERVER` go in `local.properties`. The Listen Together backend lives in [`backend/`](backend/README.md) with its own tests and deployment notes.

---

<div align="center">

<h1><a id="contributing"></a>Contributing</h1>

We welcome contributions to Glass Music! Please review our [Contributing Guide](CONTRIBUTING.md) and [Code of Conduct](CODE_OF_CONDUCT.md) before submitting a Pull Request.

[**Contributing Guide**](CONTRIBUTING.md) · [**Code of Conduct**](CODE_OF_CONDUCT.md) · [**Maintainers**](MAINTAINERS.md) · [**Additional Docs**](ADDITIONAL.md)

</div>

---

<div align="center">

<h1><a id="disclaimer"></a>Disclaimer & Legal Notice</h1>

Glass Music is an independent, community-driven third-party audio player and client. It is **not** associated with Google LLC, YouTube Music, Deezer, Telegram, or any of their parent companies.

* **No Media Hosting:** Glass Music does not host, upload, or store copyrighted music files. It operates strictly as an interface to scan local device storage or stream media directly from public, public-facing, or user-authenticated APIs.
* **Fair Use & API Usage:** This software is created solely for personal research, educational, and fair-use purposes. The user is entirely responsible for ensuring their usage aligns with their local copyright laws and YouTube Terms of Service.
* **No Ad-Blocking Guarantee:** While Glass Music focuses on providing a clean listening environment, it does not guarantee permanent bypasses or modifications to commercial third-party platform conditions.
* **Copyleft:** Glass Music is free software under the GPLv3. The license does not let anyone forbid others from selling or redistributing copies, but any distribution must come with the Corresponding Source under the same license.

</div>

---

<div align="center">

<h1><a id="license"></a>License</h1>

This project is licensed under the **GNU General Public License v3.0 (GPLv3)**. See the [LICENSE](LICENSE) file for details.

Glass Music is a rebranded fork of [BitChord](https://github.com/kushagrasinghx/BitChord), originally created by Kushagra Singh and contributors. Credit and thanks to the upstream project and its community.

</div>
