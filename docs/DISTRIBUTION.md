# Distribution

Where ThystTV is published, which version each channel gets, and what each one needs from us.
Checked against the IzzyOnDroid inclusion policy and the F-Droid build metadata reference on
2026-11-30. F-Droid submission status and companion pin updated on 2026-12-12.

## Two versions, one package name

The app builds in two versions (Gradle product flavors). Both use the package name
`com.tzii.thysttv`.

| | `full` | `foss` |
|---|---|---|
| Features | Everything, including chat translation (ML Kit), Google Cast, Cronet from Google Play services and the in-app updater | Everything else. No translation, no Cast button, no updater. Both versions use OkHttp by default; the Cronet choice in the debug network setting needs Google Play services, so foss offers only OkHttp and, on devices that have it, Android's HttpEngine |
| Google libraries | Yes | None. CI fails if one reaches it (`scripts/check-foss-build.sh`) |
| Built and signed by | Our release workflow, with the official ThystTV key | The FOSS companion workflow signs with the official ThystTV key. F-Droid rebuilds from source and verifies the signed APK. |
| Release APK size | 34.8 MB (1.8.0) | ~15.4 MB (1.7.2, local unsigned build) |

| Channel | Version | Signed by | Status |
|---|---|---|---|
| GitHub Releases | full | ThystTV | Live |
| Obtainium | full (from GitHub Releases) | ThystTV | Live; badge in the README and on the website |
| F-Droid main repository | foss | ThystTV | [F-Droid verified 1.7.2](https://gitlab.com/fdroid/fdroiddata/-/jobs/18639410019) and [merged the recipe](https://gitlab.com/fdroid/fdroiddata/-/merge_requests/60245) on December 12. Public catalog availability is still pending. |
| Droid-ify, Neo Store and other F-Droid clients | foss (from the F-Droid main repository) | ThystTV | Follows F-Droid |
| IzzyOnDroid | none | none | Not submitted (maintainer's decision, 2026-12-02) |

### Switching between them

GitHub and Obtainium ship the same full APK. The signed FOSS companion uses the same package
name and signing key, so either flavor can replace the other and keep app data when the version
code allows it. Once listed, F-Droid clients can offer a newer FOSS build as an update to a
Full installation. Installing it removes Google Cast, ML Kit translation, Play services
Cronet and the in-app updater. FOSS gets its updates through the store.

## GitHub Releases

The release workflow (`.github/workflows/release.yml`) builds only the full version
(`assembleFullRelease`) and requires exactly one APK. The foss unit tests still run in the
release test step. In short ([`RELEASE_PROCESS.md`](RELEASE_PROCESS.md) has the full
procedure):

1. After release changes merge, a `workflow_dispatch` run on `master` binds the exact
   post-merge commit, runs unit tests and lint, builds and signs the APK, verifies its package,
   version and pinned signing certificate, then uploads an RC bundle
   (`ThystTV-X.Y.Z.apk`, its checksum, `rc-manifest.json` and the manifest checksum).
2. The maintainer pushes an annotated `vX.Y.Z` tag that names the approved RC run and
   manifest digest. The tag job verifies the binding read-only and does not publish.
3. The maintainer runs `node scripts/release/publish-release.mjs vX.Y.Z --publish` locally.
   It downloads the exact RC bundle, verifies it again and publishes `ThystTV-X.Y.Z.apk`,
   `ThystTV-X.Y.Z.apk.sha256` and `rc-manifest.json`. Nothing is rebuilt or re-signed.

Users verify builds with [`APK_VERIFICATION.md`](APK_VERIFICATION.md). The in-app updater
(full only, opt-in) checks GitHub Releases.

## Obtainium

[Obtainium](https://github.com/ImranR98/Obtainium) installs and updates apps straight from
GitHub Releases, so it needs nothing from us beyond the releases themselves. The badges in the
README and in the website's install section link through Obtainium's redirect page
(`apps.obtainium.imranr.dev/redirect`), which opens
the app with ThystTV prefilled, or offers Obtainium when it isn't installed. That page carries
Obtainium's own analytics and ad script.

What the badge relies on:

- **Debug test releases (`debug-*` tags) must be published as pre-releases.** Obtainium skips
  pre-releases by default. A debug release published as a normal release would become
  GitHub's "latest". Obtainium would then offer its `com.tzii.thysttv.debug` APK, which
  doesn't match the installed app and fails to install for every Obtainium user. The in-app
  updater isn't affected: it reads a `debug-*` tag as version 0, never newer.
- **One APK per stable release.** With several APKs, Obtainium asks the user to pick one, and
  the in-app updater takes the first `.apk` asset. The release workflow enforces exactly one.
  If a release ever ships more than one APK (an ABI split, or a foss APK for reproducible
  builds), add an `apkFilterRegEx` to the badge's app JSON and make the updater choose by name
  first.

## IzzyOnDroid

**Not submitted.** On 2026-12-02 the maintainer decided not to apply. IzzyOnDroid refuses apps
"fully or in part created by generative AI tools", and this project is developed with AI
assistance in the open (`AGENTS.md`, `.agent/`). The full APK (34.7 MB for 1.7.2) is also over
its 30 MB limit. Droid-ify and Neo Store users who want the full version can use Obtainium or
GitHub instead.

The notes below are kept in case this is revisited. [IzzyOnDroid](https://izzyondroid.org/)
would ship **our signed APK**, picked up from tagged GitHub releases: the full version, the
same file as GitHub.

### Readiness (against their [inclusion policy](https://izzyondroid.org/docs/general/AppInclusionPolicy/))

| Requirement | Status |
|---|---|
| FLOSS license (SPDX) | ✅ AGPL-3.0-only |
| Public source repo | ✅ GitHub |
| Unique package name and display name | ✅ `com.tzii.thysttv` / "ThystTV" |
| Fork rules: credit the original, distinguishable name and icon | ✅ README and site credit Xtra; own name and icon |
| Developer-signed APK on tagged GitHub releases | ✅ release workflow, one APK per release |
| No `android:debuggable` / `android:testOnly` | ✅ standard release build |
| No dependency-info block in the APK signing block (IzzyOnDroid's scanner reports it; not a policy rule) | ✅ `dependenciesInfo` is off |
| Self-updater: no downloads without explicit, opt-in consent | ✅ `update_check_enabled` defaults to `false`; installs need the user to confirm. The "Check for updates on startup" switch has no summary saying where APKs come from, which a reviewer may ask for |
| Fastlane metadata in the repo | ✅ `fastlane/metadata/android/en-US` |
| Per-release changelog `changelogs/<versionCode>.txt` | ✅ committed before each tag |
| APK size: "up to 30 megabytes per app" | ⚠️ 34.7 MB, see below |
| No proprietary components, except ones essential to core functionality; no trackers | ⚠️ Google Play services Cronet, Cast and ML Kit are non-free. They are not trackers, but they are optional (foss runs without them), so expect pushback and the `NonFreeComp` anti-feature at best |
| AI policy: apps "fully or in part created by generative AI tools" are refused, and the code "should be free of it"; lack of transparency can lead to rejection | ⚠️ **Maintainer's decision before any request.** This repo documents agent-assisted development openly (`AGENTS.md`, `.agent/`, review lanes), so a request should state it up front. See "How to submit" |

### Size

IzzyOnDroid reserves "up to 30 megabytes per app" and keeps up to three versions only when
they fit in that budget. Its inclusion page says it cannot currently accept APKs over 30 MB, so
the full APK (about 34.7 MB) needs an exception and would leave room for one version only. The
largest part is ML Kit's arm64 translation library (16.4 MB uncompressed); its
x86, x86_64 and armeabi-v7a copies are already stripped, because ML Kit translation only runs
on arm64. Conscrypt's native library is the other large part, about 2 MB for each of the four
ABIs.

The foss version doesn't solve this for IzzyOnDroid: it would need a second APK on each
release, signed by us, and IzzyOnDroid would ship it instead of the GitHub file. Ask for a
size exception in the inclusion request instead, and say why: one APK per release keeps
Obtainium and the updater simple, and the extra size is ML Kit's arm64 native libraries (the language models themselves download on demand).

If they refuse, per-ABI splits are the next option: an `arm64-v8a` APK drops the other three
Conscrypt copies (about 6 MB), which should bring it under 30 MB. That means several APKs per
release, so it needs the Obtainium `apkFilterRegEx`, an updater that picks its APK by name, and
an IzzyOnDroid `ApkMatch` pattern first. Measure the split APK before proposing it.

### How to submit (maintainer, after a release)

1. Decide whether to apply at all given the AI policy above. If yes, say in the request how
   generative AI tools are used in this project; IzzyOnDroid treats discovered lack of
   transparency as grounds for rejection.
2. Make sure the latest tagged release has its APK attached and the fastlane metadata and
   changelog for its versionCode are on `master`.
3. Open an inclusion request in the IzzyOnDroid issue tracker on Codeberg
   (https://codeberg.org/IzzyOnDroid/repodata/issues), linking the repo and the
   releases page.
4. Give the `AllowedAPKSigningKeys` value. They pin our signing certificate and refuse APKs
   signed with any other key:

   ```text
   7f8a843b92561e0fff49d77589f54d95169f6b739fcf235b52d4ca6b8ab71f4a
   ```

5. Say up front: the APK is ~34.7 MB and why (size exception), the non-free components
   (Google Play services Cronet, Cast, ML Kit translation, no trackers), and that the
   updater is off by default.

After inclusion, their updater checks the releases page daily and new tagged releases appear
within about a day.

## F-Droid (main repository)

F-Droid **builds from source** on its own servers and checks the result against the signed
ThystTV companion APK. Upstream Xtra is
already there (`com.github.andreyasadchy.xtra`). The foss version exists for F-Droid: no
Google libraries, no self-updater.

### The build recipe

The [local recipe](fdroid/com.tzii.thysttv.yml) keeps the accepted 1.7.2, 1.8.0 and 1.8.1 builds and
adds the 1.8.2 build. The [F-Droid recipe](https://gitlab.com/fdroid/fdroiddata/-/blob/master/metadata/com.tzii.thysttv.yml)
tracks published companion tags.

- F-Droid runs `assembleFossRelease` using `gradle: [foss]` and `subdir: app`.
- `UpdateCheckMode: Tags ^foss-v\d+\.\d+\.\d+$` selects companion tags.
  `AutoUpdateMode: Version` adds new builds.
- `UpdateCheckData` reads `versionCode` and `versionName` at each tag. fdroidserver's
  own Gradle parsing looks for an `id("com.android.application")` or `apply plugin:` line,
  and this build declares the plugin as `alias(libs.plugins.android.application)`, so the
  recipe names the file and the two patterns instead.

It needs no `prebuild` or `sudo` steps:

- F-Droid's scanner only checks the dependency lines of the flavor it builds (`foss`,
  plus plain `implementation`), so the four `"fullImplementation"(...)` lines aren't flagged.
  If a scan does flag them, add `prebuild: sed -i -e '/"fullImplementation"/d'
  build.gradle.kts`; foss builds the same without them. Leave `gradle/libs.versions.toml`
  alone: the scanner checks catalog entries only through the dependency lines it scans, and
  deleting the `media3-cast` entry while a line still uses `libs.media3.cast` breaks the build.
- The build sets `jvmToolchain(21)` and Gradle may not download a JDK on the build server.
  The current server image (Debian trixie) installs JDK 21 by default. If the build reports a
  missing toolchain, add a `sudo` step that installs `openjdk-21-jdk-headless`.

The first build is **1.7.2** (versionCode 21), the first release with the foss flavor. Its
`commit` is the full hash of the `v1.7.2` commit, `6b36fb4ef530afc0be27ea1b5bf56f4a80cc0fe6`,
as fdroiddata's merge request checklist asks; `checkupdates` adds the builds after it.

### Signed FOSS reference APK

Dispatch `FOSS release companion` on protected `master`. The workflow builds from the exact
published 1.8.2 commit (`4549a013eb7390a0b68072ff091f46630dd377fc`) on Linux
with JDK 21. A separate job signs the unsigned artifact and
verifies the package, version and official certificate. Download the signed artifact, verify
its SHA-256 and compare it with F-Droid's unsigned APK. Upload the APK and checksum to a GitHub
**prerelease** named `foss-v1.8.2`, pointing at the same commit as `v1.8.2`.

The recipe's `Binaries` template points at the separate `foss-v%v` asset. Publish the companion
tag and its signed APK together so F-Droid can download the reference when it discovers the tag.
Preserve the published tag and APK asset permanently. Check the download without signing in and
confirm GitHub's `/releases/latest` still offers the full APK as its
only APK. Future F-Droid versions require a companion at the matching URL. Update the
workflow's pinned source and expected metadata when preparing the next release.

F-Droid publishes the upstream-signed APK after its independent source build verifies it.
The signed artifact and checksum verify the publisher and file integrity. The F-Droid build
result establishes reproducibility.

Local check: a clean checkout of `master` built with `assembleFossRelease` and no signing
keys, also with the fallback `sed` applied, produces an unsigned 15.3 MB foss APK that passes
`scripts/check-foss-build.sh`.

Checked for 1.7.2 on 2026-12-02 with fdroidserver 2.4.6, in a clone of fdroiddata with the
recipe at `metadata/com.tzii.thysttv.yml`:

- `fdroid lint com.tzii.thysttv` reports nothing.
- `fdroid rewritemeta com.tzii.thysttv` only rewrapped the two anti-feature lines; the draft
  here has its output.
- The initial `fdroid checkupdates -v --allow-dirty com.tzii.thysttv` check found `v1.7.2` / 21
  before the recipe switched to the companion tags.
- `fdroid scanner -v com.tzii.thysttv:21` finds 0 problems, so the `fullImplementation`
  lines need no `prebuild`.
- `fdroid readmeta` stops on another app's metadata in that clone, not on this file.
- A full `fdroid build` was not run locally: it needs F-Droid's build-server setup.
  fdroiddata's CI builds the recipe on the merge request.

### Anti-features

Xtra's entry lists `NonFreeNet` ("Uses TTV.lol API which is not libre. Twitch itself is not
libre.") and `Tracking` ("TTV.lol leaks your Twitch user ID and personal IP to their Russian
proxy."). ThystTV inherits the same proxy setting, so the draft lists both, with reasons that
describe this app:

- `NonFreeNet`: Twitch is a non-free network service, emotes load from BetterTTV,
  FrankerFaceZ and 7TV, and the optional stream proxy uses TTV.lol.
- `Tracking`: the stream proxy switch is off by default, but its URL is prefilled with
  TTV.lol's, so turning it on sends the viewer's IP address and the channel being watched to
  that service.

Opt-in Twitch VoD position sync (`player_twitch_vod_resume` / `player_twitch_vod_resume_write`)
does not add a new anti-feature: Twitch is already covered by `NonFreeNet`, and the feature is
opt-in, off by default, and gated by an informed-consent dialog naming the exact fields sent
(account ID, VoD ID, and playback timestamp) to Twitch's private GraphQL endpoints.

F-Droid's reviewers decide the final list. Decision (2026-12-02): submit 1.7.2 with both.
F-Droid doesn't apply `Tracking` to a feature that is opt-in, off by default and asks for
informed consent. The switch is opt-in and off, but the consent part is missing: opening the
proxy settings screen saves the TTV.lol URL (the preference stores its default when it is
shown), the screen shows a fixed summary instead of the URL (only the field's edit dialog
shows it), and nothing says what the server receives. So turning the switch on sends the
viewer's IP address and channel names to TTV.lol without the screen naming it. Xtra's entry
carries `Tracking` for the same setting.

The cost: the F-Droid client hides apps marked `Tracking` unless the user allows them in its
Anti-Features settings. To drop it, an app release has to show what the proxy sends before it
is used, for example by leaving the URL empty by default or by showing the URL and what the
server sees in the setting's summary. A small fdroiddata merge request can then remove the
flag, with the change linked.

### Metadata

F-Droid reads `fastlane/metadata/android/en-US` from the tagged commit (IzzyOnDroid would
too), so the description can't promise full-only features without saying so. The feature list
names the updater as part of the APK on GitHub Releases (what Obtainium installs), and doesn't
list translation or Cast. F-Droid also reads per-flavor metadata from
`app/src/foss/fastlane/metadata/android/`, so a foss-only description is possible later
(IzzyOnDroid reads only the root folder). F-Droid shows `changelogs/<versionCode>.txt` for each
build.

### How to submit (maintainer, after the first release with foss)

fdroiddata and its issue tracker are on GitLab, so this needs a free GitLab account.

1. Fork fdroiddata on GitLab (the fork must be public), make a branch and add the draft as
   `metadata/com.tzii.thysttv.yml`, with Unix line endings (the copy in this repo has the
   repo's CRLF endings). The first build is already filled in.
2. Run `fdroid readmeta`, `fdroid rewritemeta com.tzii.thysttv`, `fdroid lint
   com.tzii.thysttv` and, if possible, `fdroid build -v -l com.tzii.thysttv` (fdroiddata's
   CI runs the same checks on the merge request). `fdroid build` also runs the scanner.
   Then run `fdroid checkupdates -v --allow-dirty com.tzii.thysttv`: it should log the app
   as up to date (a debug message, hence `-v`), which shows that `UpdateCheckMode` and
   `UpdateCheckData` read the tag. With `UpdateCheckMode: Tags`, `AutoUpdateMode: Version`
   fills in each new build's `commit` from the tag it found (resolved to the commit hash), so
   it needs no pattern; a `Version v%v` pattern would be ignored. New builds copy the last
   one, so check that they keep `subdir: app` and `gradle: [foss]`.
3. Open the merge request from that branch against fdroiddata's `master`, titled
   "New app: ThystTV", with fdroiddata's default template filled in. Mention that it is a fork
   of Xtra with a different package name and its own name and icon, what it adds over Xtra,
   that the foss flavor exists for F-Droid, where `Binaries` retrieves the signed reference
   APK, and why each anti-feature is listed. With no request for
   packaging (RFP) issue, remove the "Closes rfp#" line.
4. Answer the reviewers on the merge request. They may ask for changes to the recipe or the
   app; recipe changes go in the same branch, and app changes need a new release tag.

The maintainer submitted [fdroiddata !60245](https://gitlab.com/fdroid/fdroiddata/-/merge_requests/60245)
on 2026-12-02. F-Droid ran the build and merged the recipe on 2026-12-12.

## Droid-ify, Neo Store and other F-Droid clients

Nothing extra to do: these clients read F-Droid-format repos. Once ThystTV is on F-Droid,
their users get the foss version from the main repo. ThystTV isn't on IzzyOnDroid, so there's
no full version in these clients; Obtainium covers that. Add a line to the README install
section when F-Droid is live, with the flavor-switching details above.

## Release checklist additions (any channel)

- Commit `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` **before** creating
  the tag. F-Droid reads it from the tagged commit.
- Keep the changelog text true for both versions: name full-only features as full-only.
- Keep `docs/APK_VERIFICATION.md` checksum table updated per release.
- Never change the release signing key silently (see APK_VERIFICATION).
- Publish every `debug-*` test release as a pre-release (see Obtainium above).
- Preserve every published `v*` release tag and `foss-v*` companion tag. F-Droid uses the
  companion tag to find the source and verify the corresponding APK.
