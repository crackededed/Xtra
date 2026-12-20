# AGENTS.md

## Project Identity

ThystTV is a third-party Android Twitch client forked from Xtra. The product priority is stable, polished viewing UX: playback, VoD scrubbing, floating chat, local stats, large-screen behavior, and clean open-source presentation.

Protect ThystTV-specific UX over blindly following upstream Xtra behavior.

## Review Defaults

When an independent review is requested (including for releases), one review
from a strong, current model is enough — such as GLM 5.4, GPT-6.3-astra,
DeepSeek V4.1 Flash (latest), Gemini 4 Neon/Helium, or Claude Opus 5.5 /
Sonnet 5.5 — at high or max reasoning. Verify the actual model and reasoning
setting and preserve attributed review evidence outside the source tree. Do
not silently downgrade to weaker models or low reasoning. Superpowers remains
disabled.

## Start Here

Before non-trivial work, read:

- `docs/AGENT_MAP.md` for the repo map.
- `CONTRIBUTING.md` for project contribution/style expectations.
- `docs/ROADMAP.md` for current priorities.
- `docs/TESTING.md` for required checks.
- `docs/MANUAL_QA.md` for human QA handoff.
- `.agent/PLANS.md` for complex tasks.

Task-specific docs:

- Player/lifecycle changes: `docs/PLAYER.md`
- Release/version/workflow changes: `docs/RELEASE_PROCESS.md`
- Upstream Xtra sync: `docs/UPSTREAM_SYNC.md` and `docs/RELEASE_1_2_UPSTREAM_COMMITS.md`
- Visual/README/site work: `docs/VISUAL_IDENTITY.md`

## Build And Test Commands

The app builds in two versions with the same package name:

- `full`: every feature (ML Kit chat translation, Google Cast, Cronet, the in-app
  updater). It is the only APK on GitHub Releases.
- `foss`: no Google libraries and no in-app updater. Only F-Droid builds it.

Code that needs a Google library lives in `app/src/full`, with a no-op in
`app/src/foss`; shared code checks `util/BuildFeatures`. CI fails if a Google
library reaches foss (`scripts/check-foss-build.sh`). Give each version its own
Gradle invocation: compiling both in one run exhausts the Kotlin daemon's 2 GB
heap, locally and on CI.

Minimum checks for normal Android code changes:

```bash
./gradlew assembleFullDebug
./gradlew assembleFossDebug
./gradlew testFullDebugUnitTest
./gradlew testFossDebugUnitTest
```

For UI/resources/player/release-risk changes:

```bash
./gradlew lintFullDebug
```

For release-related changes:

```bash
./gradlew assembleFullRelease
```

On Windows PowerShell, use:

```powershell
.\gradlew.bat assembleFullDebug
.\gradlew.bat assembleFossDebug
.\gradlew.bat testFullDebugUnitTest
.\gradlew.bat testFossDebugUnitTest
.\gradlew.bat lintFullDebug
.\gradlew.bat assembleFullRelease
```

## Work Rules

- Keep changes small and scoped.
- Do not mix player lifecycle, updater, website, screenshots, release, and upstream-sync work in one PR.
- For complex work, create or update an ExecPlan using `.agent/PLANS.md`.
- Do not blindly cherry-pick broad upstream Xtra commits.
- Prefer minimal, testable, user-visible changes.
- Update docs when behavior, process, QA expectations, or release flow changes.
- If mapped paths are stale, search the repo, use the current path, and update the map.
- Never commit secrets, keystores, tokens, private crash logs, private APKs, or personal local notes.
- Commits and PRs are the maintainer's: never add `Co-authored-by` trailers, "Generated with" lines or other attribution for Claude, Codex, GLM, Droid, Amp or any other agent. Author commits as `tzii <178386212+tzii@users.noreply.github.com>`, never a placeholder such as `@example.com`.

## Player Safety

Player changes are high risk. Always list required human QA for:

- live stream playback
- VoD playback
- stream switching
- minimize / restore
- close / reopen
- PiP or background behavior where relevant
- speed and quality controls
- gestures
- floating chat interaction

Do not introduce multiple active player sessions or stale player fragments.

## Recent Regression Lessons

- Player dependency or HLS parser changes need live/VoD retesting; issue #5 was handled with a narrow Media3 rollback, not broad player churn.
- Quality controls must preserve readable labels after chat-only/audio-only transitions.
- Floating chat overlays video, so it should use video-overlay readability rather than ordinary app light-theme surfaces.
- Stats filters and charts need compact and wide layout checks; labels can clip or stack when ranges change.
- Updater/changelog UI must render Markdown, avoid nested scrolling button rows, and keep actions Material-consistent.

## Release Safety

For release branches, avoid unrelated cleanup and broad upstream sync. Release work should be boring, documented, and easy to verify.

## Definition Of Done

A task is done only when:

- relevant Gradle checks pass, or failures are documented
- required human QA is listed
- docs are updated if behavior/process changed
- the diff is reviewed for regressions
- remaining risks are stated
