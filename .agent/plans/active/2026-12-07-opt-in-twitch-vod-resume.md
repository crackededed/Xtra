# Opt-in Twitch VoD Resume Sync

## Goal

Let signed-in ThystTV viewers opt in to syncing VoD resume positions with their
Twitch account:

1. When an online VoD opens, read the account's saved Twitch position once for
   that video and offer to jump to it when it is meaningfully ahead of current
   playback progress.
2. When the viewer pauses playback, switches VoDs, or closes/stops the player,
   optionally write their current playback position back to Twitch so twitch.tv
   and official Twitch apps pick up where ThystTV left off.

Continue Watching (`FollowedStreamsContinueWatching`) remains out of scope until
Twitch returns populated entries for either our writes or official web playback.

## Non-goals

- Do not enable Twitch VoD sync by default.
- Do not silently seek the player without user consent or overwrite local Room
  progress automatically on open.
- Do not upload historical/legacy local watch positions or local Stats data.
- Do not keep `recent()` / Continue Watching queries or the debug probe dialog
  in the production implementation.
- Do not add background periodic sync workers or telemetry (`sendSpadeEvents`).
- Do not retry uncertain writes automatically.

## Approved product decisions (Option A across all four questions)

- **Read UX:** Prompt when remote position is at least 15 s ahead of current
  playback position (after both playback load and remote read complete).
  Non-blocking auto-dismissing (~8 s) banner on touch; focusable player popup
  with Resume focused and 18 s inactivity timer (reset on key press) on Android
  TV. Completely hidden under Spoiler Shield (while retaining the remote
  baseline so pauses do not overwrite further remote progress).
- **Write trigger:** User-pause hook in each player backend (`Media3Fragment`,
  `ExoPlayerFragment`, `MediaPlayerFragment`) plus existing `PlayerFragment.savePosition()`
  calls (`close()`, `onStop()`, `startAudioOnly()`). No separate `PlayerFragment.onStop()`
  hook (avoids double-firing) and no periodic heartbeat. Known gap disclosed in
  Settings: pauses from notifications in background audio, sleep timer, swipe-away
  exits, casting after exit, and sudden process kills update Room only and are
  not sent or retried to Twitch.
- **Settings granularity:** Master switch *"Sync VoD position with Twitch"* (off
  by default, depends on `PLAYER_USE_VIDEOPOSITIONS`, gated by an explicit
  informed-consent dialog) plus write sub-toggle *"Also update Twitch when I watch"*
  (depends on master switch). Disabled with explanation when signed out; shows
  session error category if circuit-broken.
- **Flavor availability:** Both `full` and `foss` (zero Google dependencies,
  opt-in, off by default, informed consent naming account ID, video ID, and
  position sent to Twitch's private undocumented GraphQL endpoints).

## Architecture & design invariants (incorporating Grok 4.7, GLM 5.4 & Opus 5.5 reviews)

1. **Strict session gating persisted in `requireArguments()`:** Decide eligibility
   once on the first `startPlayer()` BEFORE `KEY_IGNORE_SAVED_POSITION` and
   `KEY_OFFSET` are cleared, and persist eligibility, baseline ownership and
   prompt-handled state in `requireArguments()` so `Don't keep activities`
   recreation never re-prompts or forgets explicit offsets. Skip live streams,
   clips, live rewind, offline downloads, `PLAYER_USE_VIDEOPOSITIONS == false`,
   and explicit-offset opens.
2. **Read-once, read-before-write gate & unified `remoteBaseline` rule:**
   - Run the read in `viewModelScope` (survives rotation). A read for a video
     waits on the per-video mutex if a write for that same video is still in
     flight.
   - Never write for a VoD until this ViewModel has a successful remote read
     for the current video and account. A restored baseline alone is stale.
   - Maintain a single `remoteBaselineSeconds` (set from remote read, updated on
     each accepted write). Skip writes while `targetSeconds < remoteBaselineSeconds`
     and require `abs(targetSeconds - remoteBaselineSeconds) >= 10s` when a
     baseline exists. This single rule covers dismiss, timeout, Spoiler Shield,
     PiP/minimized reads, and unanswered TV prompts.
   - Only show the prompt after both `viewModel.loaded.value == true` and remote
     read settle, checking the 15 s forward gap against live `getCurrentPosition()`
     and rejecting remote positions at or past `getDuration()` (matching
     `videoResumePosition()`).
   - Accepting calls `seek(remoteMs)`, `viewModel.saveVideoPosition(id, remoteMs)`
     directly (never `savePosition()`, which would bounce the value back to
     Twitch), keeping the baseline recorded on read. At acceptance recheck
     consent, spoiler protection, and whether playback has passed the target.
3. **Write cadence, coalescing & transport efficiency:**
   - 15 s minimum interval applies ONLY to user-pause writes; close/switch/stop
     writes always go out if the baseline/delta rule passes.
   - `@Singleton TwitchVodResumeSync` owns `CoroutineScope(SupervisorJob() + Dispatchers.IO)`,
     a per-video mutex, one in-flight write, and one latest-pending write slot
     (replacing any older pending write — coalescing, not retrying).
   - Token validation is cached in memory per `(accountId, tokenHash, clientId)`
     for up to 1 hour (never caching `expires_in=0` permanently). Production
     writes drop read-back verification (1 network call per write) with a 10 s
     timeout.
   - Session circuit breaker keyed by `accountId` stops further calls on
     `UNSUPPORTED_OPERATION`, `TOKEN_REJECTED`, `ACCOUNT_MISMATCH`,
     `CLIENT_MISMATCH`. Fixed 5-minute cooldown (no retry) on HTTP 429 or 5xx.
   - Near-end rule uses player `getDuration()` and clamps writes to
     `duration - 15 s` unless `isProcessingVoD(thumbnailUrl)` is true.
4. **Android TV prompt UX:**
   - Hosted inside `PlayerFragment.showPlayerPopup(PlayerPopupType.VOD_RESUME, ...)`
     so `dispatchTvKeyEvent()` routes keys cleanly, Resume is focused first,
     Back dismisses the prompt instead of minimizing the player, and an 18 s
     inactivity timer resets on key press.

## Verification

Automated checks:
- [ ] `.\gradlew.bat assembleFossDebug`
- [ ] `.\gradlew.bat testFossDebugUnitTest`
- [ ] `.\gradlew.bat assembleFullDebug`
- [ ] `.\gradlew.bat testFullDebugUnitTest`
- [ ] `.\gradlew.bat lintFullDebug`

Human QA required:
- [ ] Live stream, clip, live rewind, offline download, and explicit-offset VoD (zero reads/writes)
- [ ] Online VoD with remote position ahead on twitch.tv → prompt → accept seeks and saves locally; dismiss/timeout does not overwrite remote on subsequent pause
- [ ] Don't keep activities recreation (no second prompt, explicit offset still respected)
- [ ] Pause followed quickly (< 15 s) by close still writes close position
- [ ] Spoiler Shield VoD (prompt hidden; pauses do not overwrite further remote position)
- [ ] Pause / VoD switch / close → verify on twitch.tv; rapid VoD A → VoD B switch has zero cross-video writes
- [ ] Android TV VoD prompt (Resume focused, D-pad works, Back dismisses prompt without minimizing)
- [ ] Casting, then accepting prompt seeks receiver
- [ ] Background audio notification pause (updates Room only, no Twitch write — documented)
- [ ] Minimize/restore, PiP, rotation, offline close, signed-out state, floating chat, speed/quality, gestures
