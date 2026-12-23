# ThystTV Agent Map

## Staleness Note

This map reflects the current expected structure. If a listed path has moved, search the repo for the current location, use the current location, and update this map in the same PR when appropriate.

## Product Identity

ThystTV is viewer-first. Protect stable playback, fast VoD controls, floating chat, local stats, large-screen layouts, and polished open-source presentation.

## Current Source And Release Baseline

Read:

- `docs/ROADMAP.md`
- `docs/release-notes/1.9.0.md`
- `docs/release-notes/1.8.2.md`
- `docs/release-notes/1.8.1.md`
- `docs/release-notes/1.8.0.md`
- `docs/release-notes/1.7.2.md`
- `docs/release-notes/1.7.1.md`
- `docs/release-notes/1.7.0.md`
- `docs/release-notes/1.6.0.md`
- `docs/release-notes/1.5.2.md`
- `docs/release-notes/1.5.1.md`
- `docs/release-notes/1.5.0.md`
- `CHANGELOG.md`

This source targets 1.9.0/code 25. It adds chat to local live rewinds, a Drops page,
Following pins and most-watched sorting, chat filters and an optional chat delay.
Stable releases ship `full`. The separate `foss-v*`
prerelease provides F-Droid with a signed reference APK for its source build.
Database version remains 36. Version 1.8.2 is the upgrade baseline for the exact
signed-candidate QA; debug acceptance does not certify a signed release APK.
Cast stays experimental and off by default, and only in `full`. Authenticated TV
sign-in and physical Cast/TV coverage retain their documented limitations. Keep player
lifecycle and experimental Twitch sync work separate. Follow `RELEASE_PROCESS.md` for
candidate verification, review, exact-APK approval and publication.

## Contribution And Style Conventions

Read:

- `CONTRIBUTING.md`

If more code-style rules are needed later, add `docs/CONVENTIONS.md` in a separate PR.

## Main Code Areas

### Android App

- Startup/profile tooling: `baselineprofile/README.md`; generated ART rules under
  `app/src/main/generated/baselineProfiles/`. Tooling APKs use a separate `.benchmark` ID.
- App module: `app/`
- Build config: `app/build.gradle.kts`
- Main activity / app-level player entry point: `app/src/main/java/com/github/andreyasadchy/xtra/ui/main/MainActivity.kt`
- Launcher entry: `ui/main/LaunchActivity.kt` opens `MainActivity` and finishes. Keep the
  launcher filters there: `MainActivity` is singleTask, so a launcher intent sent to it
  closes the screens above it (sign-in, Settings).
- TV focus routing: `ui/main/TvNavigationFocus.kt`, `ui/player/PlayerTvFocus.kt` and `util/TvUi.kt` under the app's Kotlin package.
- Device-code sign-in: `ui/login/LoginActivity.kt`, `DeviceCodeLoginController.kt`,
  `DeviceCodeContentLayout.kt` and `DeviceCodeQr.kt`; adaptive
  `view_device_code_login.xml`, existing `AuthRepository` and token validation/storage.
  `LoginThemeRefresh.kt` re-colors the open sign-in screen on a system dark mode switch.
- Player area: `app/src/main/java/com/github/andreyasadchy/xtra/ui/player/`
- Chat/floating chat area: `app/src/main/java/com/github/andreyasadchy/xtra/ui/chat/`
- Voting from chat (#129): the poll and prediction cards' buttons are drawn by
  `ui/chat/ChatVoteCards.kt`; `ChatVotingViewModel.kt` sends votes and predictions through
  `repository/ChatVotingRepository.kt`, and `PredictionSheet.kt` (`sheet_prediction.xml`)
  picks the amount. `UnconfirmedPredictions.kt` keeps a spend without a clear answer for the
  whole process, so only that spend can be sent again. Votes, predictions and Channel Points rewards share the one-shot
  mutation client in `repository/OneShotMutation.kt` (no retries, no redirects, no body
  logging).
- Settings: `ui/settings/SettingsActivity.kt`, `SettingsSearch.kt` and `SettingsPanes.kt`;
  dedicated Spoilers screen, Player Live category, category-aware search and wide section selection.
- Stats area: `app/src/main/java/com/github/andreyasadchy/xtra/ui/stats/`
- Drops: `ui/drops/` (opened from the overflow menu, `DropsMenu.kt`) shows progress and claims a
  reward only when its button is pressed, through `repository/DropsRepository.kt`. Twitch counts
  the minutes from ordinary signed-in playback; ThystTV reports none for Drops.
- Android resources: `app/src/main/res/`
- Build versions: `full` (GitHub) and `foss` (F-Droid) flavors in `app/build.gradle.kts`.
  Google-library code (ML Kit translation, Cast) is in `app/src/full/`, with no-ops in
  `app/src/foss/`; shared switches are in `util/BuildFeatures.kt`, and
  `util/NetworkLibraryFallback.kt` resets a saved Cronet choice where no Cronet provider
  exists (foss at app start; after a settings restore, also no Play services). Full-only manifest entries (updater permission and
  receiver, Cast metadata) are in `app/src/full/AndroidManifest.xml`. Foss-only strings are
  in `app/src/foss/res/values/strings.xml`.
- Cast outside the player: `ui/player/CastSdk.kt` (full and foss) is the seam; Settings →
  Stop casting is `full/.../ui/settings/CastSessionPreference.kt`, the "Casting to <device>"
  strip is `full/.../ui/main/CastStripController.kt` with `view_cast_strip.xml` (a `Space`
  in foss), and both stop through `PlaybackSessionOwner.stopCasting()`.
- In-app updater/changelog UI: search under `app/src/main/java/com/github/andreyasadchy/xtra/ui/common/`, `app/src/main/java/com/github/andreyasadchy/xtra/ui/settings/`, and `app/src/main/res/layout/`

### Release

- Release process: `docs/RELEASE_PROCESS.md`
- Release notes: `docs/release-notes/`
- CI: `.github/workflows/ci.yml`
- Debug APK workflow: `.github/workflows/debug-build.yml`
- Release workflow: `.github/workflows/release.yml`
- Maintainer publication and verification: `scripts/release/publish-release.mjs`

### Upstream Xtra Sync

- Policy: `docs/UPSTREAM_SYNC.md`
- Living ledger: `docs/UPSTREAM_SYNC_LEDGER.md`
- 1.2 ledger: `docs/RELEASE_1_2_UPSTREAM_COMMITS.md`

### Visual And Repo Presentation

- README: `README.md`
- Current player and floating-chat media: `docs/images/features-1.7/`; 1.6 screens and recording: `docs/images/features-1.6/` (capture provenance in each README).
- Earlier control/Stats previews: `docs/images/review-1.3/`; legacy footage: `docs/images/readme/`
- Icon / branding assets: inspect `docs/images/` and launcher resources under `app/src/main/res/`
- Website/docs site: inspect `docs/index.html` before editing

## Work Classification

### Small Changes

Examples:

- typo fixes
- one string update
- one doc link
- one small screenshot replacement

Use a short plan in the PR summary. No ExecPlan required.

### Medium Changes

Examples:

- one focused player UI tweak
- one release workflow tweak
- one README/site section update
- one focused upstream port

Write a brief implementation plan before editing.

### Complex Changes

Examples:

- player lifecycle changes
- minimized-player / PiP / stream handoff work
- broad UI/resource changes
- release finalization
- upstream sync batch
- website redesign
- multi-file refactor

Use `.agent/PLANS.md`.

## Recommended Branch Names

- `agent/harness-docs`
- `agent/player-regression-fix`
- `agent/quality-dialog`
- `agent/visual-polish`
- `agent/release-sweep`
- `agent/upstream-sync-post-1.2`

## Public/Private Boundary

Public repo may contain:

- code
- docs
- agent instructions
- skills
- workflows
- issue/PR templates

Never commit:

- keystores
- API tokens
- OAuth/session tokens
- private user crash logs
- test account credentials
- unreleased private APKs
- `.private/`
