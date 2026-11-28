# Roadmap

## 1.7.1 / code 20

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

The source is prepared for 1.7.1; database version remains 36. Publication requires
the signed candidate, upgrade from official 1.7.0, exact-APK device approval and
independent release reviews. See `release-notes/1.7.1.md`, `MANUAL_QA.md` and
`RELEASE_PROCESS.md`; candidate evidence belongs in the release PR/workflow record
so recording QA does not change the frozen source SHA.

## Upgrade baseline: 1.7.0 / code 19 (published November 21, 2026)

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
