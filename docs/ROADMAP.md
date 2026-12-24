# Roadmap

## 1.9.0 / code 25 (published December 23, 2026)

- Chat that rewinds together with a live stream from the local rewind buffer, and
  replay chat that keeps going after failed requests and on growing recordings.
- A Drops page with progress and manual claims.
- Pinned followed channels and "Most watched by me" sorting.
- Local chat filters and an optional live chat delay.
- Muted VoD parts on the seek bar, labeled chapters, readable long titles and a crash
  fix for older clips.
- Mini-player list clearance and fling to close, a silent phone after a kept Cast
  session ends, upside-down portrait, and a clearer, ad-break-only proxy path.

The upgrade baseline is 1.8.2. Database version 36 stays unchanged. See
[release notes](release-notes/1.9.0.md) and [signed upgrade checks](MANUAL_QA.md).
[GitHub Release 1.9.0](https://github.com/tzii/ThystTV/releases/tag/v1.9.0)
uses the signed Full APK from `fed102840`. F-Droid tracks the separate FOSS
companion tag (`foss-v1.9.0`) on the same commit.

After 1.9: resume a VoD by itself after a lost connection stops it, release two chat
and channel adapters that outlive their views (reported by LeakCanary), and look into a
VoD playlist that only covers 30 seconds once one can be captured. Swapping the stream
during ads stays out of scope.

## 1.8.2 / code 24 (published December 20, 2026)

- Fixed animated 7TV name paints covering usernames and adjacent message text (#168).
- Optional alternating backgrounds for live and replay chat, preserving
  message highlights and floating chat.
- Explanations for the stream and video player type fields.

The upgrade baseline is 1.8.1. Database version 36 stays unchanged. See
[release notes](release-notes/1.8.2.md) and [signed upgrade checks](MANUAL_QA.md).
[GitHub Release 1.8.2](https://github.com/tzii/ThystTV/releases/tag/v1.8.2)
uses the signed Full APK from `4549a013e`. F-Droid tracks the separate FOSS
companion tag (`foss-v1.8.2`) on the same commit.

## 1.8.1 / code 23 (published December 17, 2026)

- Local, account-scoped Continue Watching (**Resume**) shortcut in the Android TV
  navigation rail (default Media3 player, spoiler-safe).
- Stream volume level icon, TalkBack state, exact slider persistence across mute,
  touch drags and reopen without a 100% flash, and top-anchored **More → Stream volume**
  when the quick button is hidden (#164).
- **More → Quality** stays open while stream quality options load, and Twitch VoD
  resume sync handles `?t=0` links, TV dialog focus, failed VoD links and transient
  30-second HLS startup durations cleanly.

The upgrade baseline is 1.8.0. Database version 36 stays unchanged. See
[release notes](release-notes/1.8.1.md).
[GitHub Release 1.8.1](https://github.com/tzii/ThystTV/releases/tag/v1.8.1)
uses the signed Full APK from `280c3b10b`. F-Droid tracks the separate FOSS
companion tag (`foss-v1.8.1`) on the same commit.

## 1.8.0 / code 22 (published December 12, 2026)

- Android TV navigation rail, launcher banner, playback keys and a switcher for
  followed live channels.
- Optional Twitch VoD resume and separate progress updates. Each new opt-in
  starts read-only. Network quality defaults apply during live and VoD playback.
- Channel emotes, explicit chat autocomplete triggers, offline emotes and
  cheers, live uptime and the F-Droid beta tester's browsing and proxy feedback.

The upgrade baseline is 1.7.2. Database version 36 stays unchanged. See
[release notes](release-notes/1.8.0.md) and [signed device checks](MANUAL_QA.md).
[GitHub Release 1.8.0](https://github.com/tzii/ThystTV/releases/tag/v1.8.0)
uses the signed Full APK from `4dfe9cfb8`. F-Droid merged the 1.7.2 recipe
and tracks the separate FOSS companion tags for updates.

## Upgrade baseline: 1.7.2 / code 21 (published December 2, 2026)

- Vote in chat polls and predictions from the chat cards (#129): one-tap free poll
  votes with result bars, and a prediction sheet with balance, 10/100/1K/custom
  amounts, a fresh balance read, the 10-point minimum and a saved transaction ID so
  an unconfirmed spend can only be retried, never sent twice.
- Signed-in chat history from Twitch GraphQL (upstream `0804ce1bf`), on by default
  with a Chat → Messages switch; Twitch's history lacks sub/raid, timeout/ban,
  chat-cleared and deleted-message notices, and the third-party service remains the
  fallback when Twitch's history can't be loaded.
- Cast stop outside the player: notification Stop casting (lock screen on Android
  13+), Settings and the new "Casting to <device>" strip end the session without a
  phone handoff and close the open player; downloads get the play-here offer.
- Sign-in screen follows a live dark mode switch with "Change based on device theme"
  on (#118); a restored Cronet choice falls back to OkHttp where no provider exists.
- First full/foss release: `full` is the only GitHub/Obtainium APK; `foss` (no Google
  libraries or updater) is for F-Droid to build from the tag.

Published from RC2 (`6b36fb4ef`, release run 46880004931); database version remains
36. RC1 was withdrawn after device QA, and #152 fixed what it found. The candidate
evidence is recorded on #151. See `release-notes/1.7.2.md`. The F-Droid recipe
(`docs/fdroid/com.tzii.thysttv.yml`) is filled in and checked for `v1.7.2`, and was
submitted as fdroiddata !60245. IzzyOnDroid is not planned
(`DISTRIBUTION.md`).

## Previous release: 1.7.1 / code 20 (published November 29, 2026)

- Rebuilt floating chat card: drag flush to any edge or corner from the top drag
  bar (taps pass through to chat, side-edge drags override gesture navigation),
  resize from the corner grip while player controls show, and restyle live via **Aa**
  (Clear/Shade/Solid, three text sizes, Bold, Fade old messages, Reply bar) with
  per-channel memory carrying over 1.7.0 positions.
- Quiet auto-refresh on Following → Live every two minutes and on return (#128),
  preserving scroll position and waiting offline; tap shield on chat poll,
  prediction and room-status cards (#129); Helix `/timeout` durations sent in seconds.
- Player, gesture and reliability fixes: Watch from beginning starts at 0:00, VoD
  controls stay hidden through rebuffers, Display mode picker dismisses with Cancel,
  pinch/short-seek gesture edge cases (#121), clip chat downloads on deleted VoDs
  (#117), settings backup restore persistence (#120) and upstream German strings.

See `release-notes/1.7.1.md` for the previous release's scope and limitations.

## Previous release: 1.7.0 / code 19 (published November 21, 2026)

- Material 3 Expressive gesture sliders and optional "Number in the center"
  indicator style, with smooth 1% brightness/volume, accelerating VoD seek with
  length caption (spoiler-free aware), pace-adjusted haptics and cutout edge fixes.
- Resilient chat reconnection over weak connections with bounded connect/handshake
  timeouts, 1-minute silent-drop detection, 10s hold backoff reset and clean
  live-download chat socket teardown.
- Sign-in preserved across 2FA app switches (`LaunchActivity`), folding and resize;
  dedicated Spoilers settings screen, category-aware search and two-pane selection.
- Single-row portrait live controls, Settings "Stop casting" row, fixed
  `clips.twitch.tv` header order and embed links, and clip download duration/chat
  window fixes.

See `release-notes/1.7.0.md` for the previous release's scope and limitations.

## Previous release: 1.6.0 / code 18 (published November 13, 2026)

- Spoiler Shield for channels and categories across lists, the player,
  notifications, bookmarks and downloads.
- Create clip on live streams, then watch it in ThystTV, copy, share or edit it;
  Android TV approves on another device.
- "Watch last 3 minutes" and an opt-in local rewind buffer for live streams.
- Two-pane Settings on wide windows and a compact download progress card.
- Sign-in keeps the current account until a new grant is confirmed; chat timers
  and cards survive sleep and screen rebuilds.

See `release-notes/1.6.0.md` for the previous release's scope and limitations.

## Previous release: 1.5.2 / code 17 (published November 2, 2026)

- Landscape swipe to show/hide chat, with a chat-side strip on seekable media.
- Optional extended zoom past Fill and one-finger dragging while magnified.
- Restored-player startup/ownership fixes and deferred PiP Audio only intent.
- A 16:9 mini-player on landscape phones, foldables and tablets; scrollable
  gesture-guide rows on short screens.

See `release-notes/1.5.2.md` for the previous release's scope and limitations.

## Previous release: 1.5.1 / code 16 (published October 28, 2026)

- Live casting fixed for Chromecast with Google TV (#62); VoDs stay on the phone.
- "Stop casting and play here" when a VoD is opened while casting (#64).
- VoDs and downloads resume at their saved position again (#63).

See `release-notes/1.5.1.md` for the previous release's scope and hardware
limitations. Live casting, clips, live switching and disconnect were checked on
a Chromecast with Google TV during development; receiver/device limits stay
explicit in the release QA handoff.

## Previous release: 1.5.0 / code 15 (published)

- VoD seek previews, portrait live rewind and chat/performance improvements.
- Media3 1.11.1, bounded live recovery and background VoD/clip retries.
- Optional portrait PiP chat and TV sign-in from a phone.
- Experimental Google Cast, off by default, with a separate default-off option
  to keep receiver playback after the app closes.
- Enlarged-text navigation fixes and corrected VoD replay chat.

Version 1.5.0/code 15 is published. See `release-notes/1.5.0.md` for changes,
upgrade guidance and limitations. Physical Cast/TV and authenticated TV sign-in
remain unverified; Cast is experimental and off by default. Follow
`RELEASE_PROCESS.md` when preparing the next release.

## Previous release: 1.4.0 (published October 13, 2026)

- Selective Xtra feature ports: live notification reliability, Channel Points
  rewards, exact quality variants with a metered Wi-Fi preset, and
  recording-backed live rewind (#30-#33).
- Free pinch zoom between Fit and Fill (#37) and an opt-in spoiler-free mode for
  VoDs (#38, issue #34).
- Fixes for settings drag order (#35), the gesture guide in PiP (#36) and a
  closed-player memory leak (#39).
- A half-folded layout for foldables (#43) and spoiler-free VoDs hiding the
  length in the games and download dialogs too (#42).

Version 1.4.0/code 14 is published. See `release-notes/1.4.0.md` for its scope,
upgrade guidance and limitations, and `RELEASE_PROCESS.md` for the release flow.

## Previous target: 1.3.1 (published September 30, 2026)

- Larger brightness/volume gesture feedback on large video surfaces.
- Compatible upstream correctness and localization changes with a ledger.
- D-pad navigation and visible focus for the existing Android TV interface
  (issue #24).

## Previous 1.2 priorities (historical)

### P0
- show current speed in the player speed button
- make VoD seek scrubbing significantly more responsive
- fix minimized-player black bars / ugly surface background behavior
- refresh the adaptive icon background so the mark does not blend into the background
- add polished screenshots to the README and site
- create stronger repo visual branding / social preview

### P1
- verify large-screen layouts more rigorously
- improve split-screen / resized-window behavior
- strengthen release process and repo health files
- clean up leftover branches and docs

## Guiding priorities
1. stability first
2. player UX second
3. visual polish third
4. new features after confidence is restored
