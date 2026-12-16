# TV Continue Watching

## Goal
Reach an unfinished online VoD from the Android TV rail in two presses without
autoplay, a launch-time network request, or publishing viewing details on screen.

## Non-goals
No player lifecycle, phone layout, progress upload, account consent, database
schema, version number, signing or release changes. No backlog of viewing history.

## Current context
The positions table has IDs and milliseconds, not owners or dates. The selected
rail destination receives initial focus. PlayerFragment already gates explicit
timestamps and rewind; MainActivity already owns playback and Back navigation.

## Files likely involved
- ui/main: MainActivity, MainViewModel, TvNavigationFocus and TV-only helper
- ui/player/PlayerFragment, ui/settings/SettingsViewModel
- VideoPositionsDao, PlayerRepository, TV header layout, tests and manual QA

## Risks
Risk level: medium. Protect account boundaries, never focus the shortcut on launch,
and discard lookups after navigation. Do not start a second player.

## Human approval
Required before implementation: no. Local, reversible, user-requested work only.

## Implementation steps
1. Keep one account-owned checkpoint for eligible TV saves. Do not query
   global Room positions for this shortcut; an outgoing player can save late.
2. Add a TV rail action. Resolve current metadata only after a deliberate press.
3. Exercise eligibility, D-pad behavior and cancellation; document device gaps.

## Verification
- [ ] assembleFullDebug, assembleFossDebug
- [ ] testFullDebugUnitTest, testFossDebugUnitTest, lintFullDebug
- [ ] TV, phone, and player regression checklist in docs/MANUAL_QA.md.

## Progress log
- 2026-12-16: Inspected 1.8.0 launch, local progress and sync paths. Planned TV-only shortcut.

- 2026-12-16: Implemented one local, account-checked marker, TV header and
  cancellation. Review found an account-switch case and missing response-ID
  check; process-wide marker invalidation and an actual GraphQL ID check now
  cover these. Added negative tests for both.
- 2026-12-16: Standalone JUnit: 4 marker and 4 existing position tests passed.
  Two further isolated store checks passed with in-memory preferences.
  Android resource compilation passed. The controller and navigation passed an
  isolated type check against Android 36 and Material with app R/Video stand-ins.
  Offline Gradle could not acquire its shared cache lock. The full builds,
  Robolectric and hardware checks remain unverified.

- 2026-12-16: Final review of the combined 1.8.1 candidate identified a same-VoD
  cross-account race: a late global row or retained former player could replace
  the new account's resume position. The local checkpoint now includes its own
  progress; Media3 checks ownership at source dispatch and overrides any same-ID
  retained position. Legacy player modes do not offer the shortcut.
- 2026-12-16: Offline passed 13 tests (four checkpoint policy, six saved/source
  position tests and three simulated preference-store cases including a delayed
  same-ID write). Controller/navigation type-checked with platform/Material jars
  and app R/Video stand-ins. The real Room, remote UI and real Exo handoff tests
  were added for CI; full Gradle, APK installation and devices remain unverified.

## Decisions
Use one scoped checkpoint rather than guessing by video ID. Keep titles,
preview images and progress off the rail, even in accessibility labels.

## Final PR summary draft
TV-only resume shortcut. Standalone checks above; see docs/MANUAL_QA.md for device gaps.
