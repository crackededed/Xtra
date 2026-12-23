<p align="center">
  <img src="docs/images/banners/minimal/readme-clean.png" width="100%" alt="ThystTV — violet gem logo and white and cyan wordmark on a dark geometric background">
</p>

<h1 align="center">ThystTV</h1>

<p align="center">
  An open-source Twitch client for Android, with polished playback, floating chat, local viewing stats, and large-screen layouts.
</p>

<p align="center">
  <a href="https://github.com/tzii/ThystTV/releases/latest"><img alt="latest release" src="https://img.shields.io/github/v/release/tzii/ThystTV?style=for-the-badge"></a>
  <a href="https://github.com/tzii/ThystTV/actions/workflows/ci.yml"><img alt="CI" src="https://img.shields.io/github/actions/workflow/status/tzii/ThystTV/ci.yml?style=for-the-badge&label=CI"></a>
  <a href="https://github.com/tzii/ThystTV/blob/master/LICENSE"><img alt="license AGPL-3.0" src="https://img.shields.io/github/license/tzii/ThystTV?style=for-the-badge"></a>
  <img alt="Stars" src="https://img.shields.io/github/stars/tzii/ThystTV?style=for-the-badge">
</p>

<p align="center">
  <a href="#screenshots">Screenshots</a>
  ·
  <a href="#what-thysttv-adds">Features</a>
  ·
  <a href="#build-from-source">Build</a>
  ·
  <a href="#credit">Credit</a>
</p>

---

## What is ThystTV?

**ThystTV** is a third-party Twitch client for Android. It is based on [Xtra](https://github.com/crackededed/Xtra), with ThystTV-specific work aimed at making the viewing experience cleaner, faster, and more comfortable on phones, tablets, and large displays.

**[ThystTV 1.9.0](docs/release-notes/1.9.0.md)** rewinds chat together with a live stream, shows your Twitch Drops progress, pins and sorts the channels you follow, and lets you filter or delay live chat. [Download the latest official signed APK](https://github.com/tzii/ThystTV/releases/latest).

> ThystTV is a fork of Xtra. A lot of credit goes to the Xtra project for the foundation this app builds on.

## Screenshots

Native captures on an Android 16 emulator: the player from a 1.7.1 test build ([capture details](docs/images/features-1.7/README.md)) and 1.6 screens ([capture details](docs/images/features-1.6/README.md)).

<table>
  <tr>
    <td width="50%" align="center" valign="top">
      <strong>Seek slider</strong><br><br>
      <img src="docs/images/features-1.7/gesture-seek.webp" alt="VoD seek slider with the change, target time and video length, while floating chat fades back" width="420">
    </td>
    <td width="50%" align="center" valign="top">
      <strong>Brightness at the edge</strong><br><br>
      <img src="docs/images/features-1.7/gesture-brightness.webp" alt="Brightness slider at the left edge while floating chat fades back on the right" width="420">
    </td>
  </tr>
</table>

<table>
  <tr>
    <td width="50%" align="center" valign="top">
      <strong>Spoiler Shield</strong><br><br>
      <img src="docs/images/features-1.6/spoiler-shield.png" alt="Native ThystTV Spoiler Shield manager with a protected Chess category and a timed rule" width="288">
    </td>
    <td width="50%" align="center" valign="top">
      <strong>Local live rewind</strong><br><br>
      <img src="docs/images/features-1.6/live-buffer.png" alt="Native ThystTV Player settings showing the optional local rewind buffer and its storage budget" width="288">
    </td>
  </tr>
</table>

<p align="center">
  <strong>Two-pane Settings on wide windows</strong><br><br>
  <img src="docs/images/features-1.6/settings-wide.png" alt="Native ThystTV Settings with a section list beside the open Player settings on a wide window" width="900">
</p>

[Watch the new Spoiler Shield recording](docs/images/features-1.6/spoiler-shield.mp4): apply a timed category rule and review it in the manager. The recording is silent and uses an anonymous emulator.

## Floating chat

Floating chat keeps chat on screen during full-screen playback, so the video doesn't have to shrink into a split layout. In 1.7.1 it is a rounded card: drag it by the thin bar at its top to anywhere on screen, right up to the edges, and resize it from the corner grip while the player controls show. Each channel remembers its size and spot. Pick Clear, Shade or Solid from **Aa**; menus open above the card, and it fades back during gesture sliders.

<p align="center">
  <a href="docs/images/features-1.7/floating-chat.mp4"><img src="docs/cropped/watch-player.webp" alt="Full-screen playback with the floating chat card on the right of the picture" width="760"></a>
</p>

<table>
  <tr>
    <td width="33%" align="center" valign="top">
      <strong>Clear</strong><br><br>
      <img src="docs/images/features-1.7/floating-chat-clear.webp" alt="Floating chat with the Clear background: text only over the video" width="280">
    </td>
    <td width="33%" align="center" valign="top">
      <strong>Aa</strong><br><br>
      <img src="docs/images/features-1.7/floating-chat-appearance.webp" alt="Chat appearance popover above the floating chat card" width="280">
    </td>
    <td width="33%" align="center" valign="top">
      <strong>Solid</strong><br><br>
      <img src="docs/images/features-1.7/floating-chat-solid.webp" alt="Floating chat with the Solid background" width="280">
    </td>
  </tr>
</table>

<p align="center">
  <a href="docs/images/features-1.7/floating-chat.mp4">Watch the floating chat demo (MP4, silent)</a> · <a href="docs/images/features-1.7/README.md">Capture details</a>
</p>

## What ThystTV adds

### Playback and live rewind

- VoD seek previews when Twitch provides storyboards, fast scrubbing, saved positions and replay chat.
- Swipe for seek, speed, brightness and volume. Swipe sideways in landscape to show or hide chat.
- Pinch between Fit and Fill; enable extended zoom to magnify further and drag the picture.
- Rewind through the broadcast's recording, including **Watch last 3 minutes**, then return with Go live.
- Optional **local rewind buffer** for streams without a recording: 250 MB–2 GB, default player only, at least 1 GB free storage. It keeps video from the current viewing session and clears shortly after leaving. Rewinding shows the chat from that moment.
- Muted parts of a VoD marked in red on the seek bar, and labeled chapters.
- Exact quality picks by resolution, frame rate, codec and bitrate, including a metered Wi-Fi default. Quality, Speed, Stream volume and More use consistent overlays.
- A 16:9 mini-player, background audio, and optional read-only live chat below portrait PiP video.

### Spoilers and clips

- **Spoiler Shield** hides titles and previews for selected channels or categories until removed, or for 24 hours, 3 days or 7 days. Reveal an individual item when ready.
- Shielded titles stay hidden across supported lists, the player and notifications. Chat and shared links remain outside the shield; notification changes during playback apply at the next stream start.
- **Spoiler-free VoDs** hide lengths, seek bars and watched progress, including downloads. System media controls may still show length.
- Create a **5–60 second live clip**, then watch it in ThystTV, copy, share or open Twitch's editor. TV approval happens on another device. Requires sign-in and clip permission; captures the live broadcast, not a rewind position or a VoD.

### Chat and notifications

- Floating chat over full-screen video in Clear, Shade or Solid: drag it anywhere and resize it from the corner, with its size and spot remembered per channel; third-party emotes and chat replay remain available.
- Hide chat by username, word or phrase, or delay live chat by up to 30 seconds. Both start off.
- Redeem custom Channel Points rewards after an explicit confirmation.
- Follow your **Twitch Drops** progress and claim earned rewards yourself. Most game rewards need a linked game account.
- Pin channels in Following, or sort by the ones you watch most in ThystTV.
- Live notifications respect per-channel settings and avoid repeat alerts.
- Poll and prediction timers account for time spent asleep, and event cards survive chat screen rebuilds.

### Phones, foldables and TV

- Half-folded layouts put video above the hinge or beside chat in book posture.
- Two-pane Settings on windows at least 840dp wide; compact screens keep one pane.
- Android TV D-pad navigation and sign-in from a phone with a QR or activation code.
- **Experimental Google Cast**, off by default: live streams and clips with the default player, Google Play services and a compatible receiver on the same network. VoDs and downloads play on the phone. Keeping receiver playback after closing the app is a separate opt-in setting.

### Local stats, downloads and updates

- On-device viewing time, favorite channels, category breakdowns and streaks.
- Video downloads with compact progress indicators and local playback.
- In-app update checks, rendered release notes and links to the GitHub release.
- New sign-in grants preserve the current account until confirmed.

## Build from source

Recommended local setup:

- Android Studio, current stable release
- JDK 21
- Android SDK matching the project configuration

```bash
./gradlew assembleFullDebug
./gradlew assembleFossDebug
./gradlew testFullDebugUnitTest
./gradlew testFossDebugUnitTest
./gradlew assembleFullRelease
```

On Windows:

```powershell
.\gradlew.bat assembleFullDebug
.\gradlew.bat assembleFossDebug
.\gradlew.bat testFullDebugUnitTest
.\gradlew.bat testFossDebugUnitTest
.\gradlew.bat assembleFullRelease
```

## Download and install

Download the latest APK from [GitHub Releases](https://github.com/tzii/ThystTV/releases/latest). Each release includes an APK checksum; verify the package, checksum, and official signing certificate with the [APK verification guide](docs/APK_VERIFICATION.md) before installing or upgrading.

<p>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.tzii.thysttv%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Ftzii%2FThystTV%22%2C%22author%22%3A%22tzii%22%2C%22name%22%3A%22ThystTV%22%7D"><img src="docs/images/badges/obtainium.png" alt="Get it on Obtainium" height="48"></a>
</p>

[Obtainium](https://github.com/ImranR98/Obtainium) installs ThystTV from the same GitHub Releases and updates it when a new release is published. By default it skips pre-releases, which is how the debug test builds are published.

ThystTV is distributed independently. It is not affiliated with, endorsed by, or sponsored by Twitch Interactive or Amazon.

## Documentation

- [Roadmap](docs/ROADMAP.md)
- [Testing guide](docs/TESTING.md)
- [Manual QA](docs/MANUAL_QA.md)
- [Player notes](docs/PLAYER.md)
- [Gesture system](docs/GESTURE_SYSTEM.md)
- [Release process](docs/RELEASE_PROCESS.md)
- [1.6.0 release notes](docs/release-notes/1.6.0.md)
- [1.5.2 release notes](docs/release-notes/1.5.2.md)
- [1.5.0 release notes](docs/release-notes/1.5.0.md)
- [1.4.0 release notes](docs/release-notes/1.4.0.md)
- [1.3.1 release notes](docs/release-notes/1.3.1.md)
- [Distribution policy](docs/DISTRIBUTION.md)
- [APK verification guide](docs/APK_VERIFICATION.md)
- [Security policy](SECURITY.md)
- [Upstream sync policy](docs/UPSTREAM_SYNC.md)
- [Upstream sync ledger](docs/UPSTREAM_SYNC_LEDGER.md)
- [Visual identity](docs/VISUAL_IDENTITY.md)

## Contributing

Contributions should stay focused, reviewable, and easy to test. For UI work, include screenshots. For player or gesture changes, include manual test notes for live playback, VoDs, orientation changes, and minimize/restore behavior. Report bugs through [GitHub Issues](https://github.com/tzii/ThystTV/issues).

Read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a non-trivial pull request.

## Credit

ThystTV is based on [Xtra](https://github.com/crackededed/Xtra). The upstream project deserves major credit for the base client, architecture, and years of work that made this fork possible.

## License

ThystTV is licensed under the [GNU Affero General Public License v3.0](LICENSE).
