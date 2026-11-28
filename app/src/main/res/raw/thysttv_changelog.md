# ThystTV 1.7.1

ThystTV 1.7.1 rebuilds floating chat as a rounded card you can drag anywhere and restyle from the player, reloads Following → Live on its own so ended streams drop out, and fixes rewinding from the beginning, timeouts sent from chat, clip chat downloads, restored settings, taps on chat poll cards and several gesture and player edge cases.

## Floating chat

- Floating chat is a rounded card that fills with chat. Drag it from the thin bar at its top to anywhere on screen, flush against every edge and corner; it stays exactly where you drop it, kept clear only of camera cutouts, the system bars and the keyboard. A tap on the bar still reaches the chat underneath.
- Showing the player controls brings up the card's header (**Aa**, message box and close) and a resize grip on the corner facing the video. With the controls hidden, nothing extra covers the video; a resize you started finishes even if the controls hide.
- **Aa** switches the background between **Clear** (outlined text only), **Shade** and **Solid**, picks one of three text sizes, and turns **Bold text**, **Fade old messages** and **Reply bar** on or off (also in Settings → Chat), without reconnecting chat.
- Each channel remembers the card's size and position; positions saved by 1.7.0 carry over.
- Quality, Speed and More draw in front of the card, and it fades back while you swipe brightness, volume, seek or speed.
- With gesture navigation, dragging a card that sits against a side edge moves the card instead of going back.

## Lists and chat

- Following → Live reloads by itself every two minutes while it is on screen, and right away when you come back to an older list, so streams that ended leave the list without a pull to refresh. The reload is quiet, keeps your scroll position unless you are at the top, and waits while you are offline instead of emptying the list (#128).
- Taps on chat poll and prediction cards and on the room status banner no longer open the menu of the message behind them; their close buttons still work (#129).
- `/timeout user 10m` sent through Helix now times the user out for ten minutes instead of banning them permanently.

## Player and gestures

- **Rewind live stream → Watch from beginning** starts at the beginning instead of about 30 seconds before the live edge, also after a restart.
- A VoD that rebuffers no longer brings hidden controls back up.
- The Display mode dialog closes with **Cancel** instead of **No**.
- Lifting either finger of a pinch commits it, even with a third finger down; a pinch fades the controls out like seek and speed do; and a player shorter than 94 dp shows the seek track without clipping its caption (#121).

## Downloads, backups and translations

- A clip download with chat finishes with the chat it saved when the clip's VoD was deleted, instead of staying "Downloading"; other chat failures leave the download resumable (#117).
- Restoring a settings backup is no longer undone by the next settings change (#120).
- Updated German translation from upstream Xtra.

## Scope and limitations

Google Cast remains experimental and off by default. While the player controls show, the floating chat header can cover what sits under it, including a pinned poll or prediction card's close button and, with the card in a top corner, the player's own top-row buttons; move the card or let the controls hide to reach them. New strings fall back to English where not yet translated.

## Upgrading

Version 1.7.1 uses version code 20 and database version 36, unchanged from 1.7.0. Install the official signed APK over official 1.7.0 to retain accounts, settings, Stats, bookmarks, downloads and floating chat positions. Debug builds use a separate application ID.

See the [APK verification guide](https://github.com/tzii/ThystTV/blob/master/docs/APK_VERIFICATION.md) for checksum and official signing-certificate verification.

# ThystTV 1.7.0

ThystTV 1.7.0 redesigns player gesture feedback with Material 3 Expressive sliders and an optional centered-number style, smooths brightness, volume and accelerating VoD seek gestures, keeps chat reconnecting over weak connections, keeps sign-in open when returning from an authenticator app, and refines Settings, portrait live controls, Cast stop controls and clip links/downloads.

## Gesture feedback and controls

- Gesture feedback uses Material 3 Expressive sliders with no extra clutter: brightness and volume show a vertical slider at the edge you swipe (including in small windows and with side chat open), while seek, speed and pinch zoom show a top slider with the change (`+1:25`, `1.50x`, `Fill`) and a start dot.
- A seek shows the target time and the VoD's length under the slider (`24:00 / 3:12:45`) and reads "Cancel" when you drag back to where you started. Spoiler-free VoDs show the target time only, in both styles.
- New setting, **Gesture indicator**: choose **Number in the center** to display every gesture as one clean centered number instead of sliders.
- Seek swipes use an accelerating curve (precise for short corrections, about an hour across a landscape phone on long VoDs, scaled to full width on short videos) and require a clearly sideways drag before claiming, so wobbling vertical swipes stay brightness or volume on both live streams and VoDs.
- Brightness and volume follow your finger smoothly in 1% steps, stay clear of camera cutouts and RTL edges, and no longer hit a wide deadzone on the camera-cutout side when drawing behind cutouts.
- Gesture haptics tick evenly through volume steps, brightness, speed quarters and pace-adjusted seek intervals, with detents at the start and bumps at range limits.

## Settings and portrait controls

- Settings adds a **Spoilers** screen under Watching holding **Spoiler Shield** and **Spoiler-free VODs**, and groups the local rewind buffer under **Player > Live**. Saved preferences and backups are unchanged.
- Settings search matches section titles as well as setting titles, displays the section beside the screen name, and updates the highlighted section immediately on two-pane wide screens.
- Portrait live-player controls stay on one bottom row with compact uptime/viewer indicators, centered play/pause, and horizontal overflow for extra buttons or large text.

## Chat reconnection and downloads

- Chat, channel points, polls and 7TV sockets keep retrying with capped backoff up to 30 seconds instead of giving up after ~20 seconds of weak signal, bound connect/handshake timeouts, detect silent chat drops after one quiet minute instead of four and a half, and only reset backoff after a connection holds for 10 seconds.
- Live downloads with **Download chat** now close their chat socket and reconnect loop when the download finishes.
- Clip downloads retain known durations from channel/category lists and the player, hide unknown lengths and negative source offsets, and finish as Downloaded even when a fresh clip has no VoD offset yet or its VoD was deleted.

## Sign-in, clip links and Cast

- Leaving Twitch sign-in to fetch a 2FA code from an authenticator, SMS or email app and returning via the ThystTV app icon keeps sign-in (or Settings) open instead of closing it, and sign-in survives folding, split-screen resizing and dark-mode changes.
- `clips.twitch.tv/<slug>` and `clips.twitch.tv/embed?clip=<slug>` links open with their channel name, replay chat and Watch full video again.
- An active Cast session can now be ended with **Stop casting** at the top of Settings, even after closing the player.

## Scope and limitations

Google Cast remains experimental and off by default. On Android, home-screen icons pinned directly to the older `MainActivity` component by some launchers before 1.7.0 may continue using the old launch path until re-linked. Silent NAT drops on the 7TV event socket remain a pre-existing limitation tracked for a follow-up. New strings fall back to English where not yet translated.

## Upgrading

Version 1.7.0 uses version code 19 and database version 36, unchanged from 1.6.0. Install the official signed APK over official 1.6.0 to retain accounts, settings, Stats, bookmarks and downloads. Debug builds use a separate application ID.

See the [APK verification guide](https://github.com/tzii/ThystTV/blob/master/docs/APK_VERIFICATION.md) for checksum and official signing-certificate verification.

# ThystTV 1.6.0

ThystTV 1.6.0 adds Spoiler Shield, live clip creation, a three-minute rewind
preset and an optional local rewind buffer. Settings use two panes on wide
screens, download progress is easier to read, and sign-in and chat timers are
more reliable.

## Spoiler Shield

- Long-press a stream, or use the ⋮ menu on a VoD or clip, to hide titles and
  previews for its channel or category: until you remove it, or for 24 hours,
  3 days or 7 days. An eye button reveals a single item.
- Shielded titles stay hidden in bookmarks, downloads, team cards, the channel
  page, the player title, the media notification and live notifications.
- Add or remove channels and categories in Settings > UI.

## Live rewind

- Live rewind offers "Watch last 3 minutes". Like the other presets, it plays
  the broadcast's recording.
- Local rewind buffer, off by default in Player settings > Videos, saves the
  live video you're watching (250 MB to 2 GB) so a rewind works even when the
  broadcast has no recording. It uses the default player, needs 1 GB of free
  storage, and is deleted shortly after you leave the stream.

## Clips

- Create clip in the live player's More menu sets a title and a length of 5 to
  60 seconds and captures the live broadcast through Twitch. A direct player
  button can be turned on in Player buttons settings.
- When the clip is ready you can watch it in ThystTV, copy its link, share it
  or open Twitch's editor. Watching it replaces the live stream in the player.
- Android TV creates clips by approving a code on another device.
- Accounts signed in before this version are asked once to grant the clip
  permission. Cancelling keeps the current sign-in.

## Settings and downloads

- On windows at least 840dp wide (tablets, unfolded foldables, landscape
  phones), Settings shows the sections list beside the open section instead of
  stretching every row across the screen. Narrower windows are unchanged.
- Download progress is a small label and a thin bar in the corner of the
  picture instead of large text across the card, and the dates wrap instead of
  overlapping on narrow cards.
- Download cards reused while scrolling no longer show another download's
  dates, title or Start/End labels.

## Sign-in and chat

- Granting a new permission no longer signs you out first. The current sign-in
  stays until the new one is confirmed, and the app restarts only if the
  account changed.
- Sign-in requests give up after 20 seconds on every network library, so a
  stalled connection can't hold a sign-in screen open.
- Poll and prediction countdowns show the real time left after the phone has
  slept, and channel points no longer report a burst of missed minutes on wake.
- Raid, poll and prediction cards stay up when the chat screen is rebuilt, and
  the chat-mode banner stays up for its full five seconds.
- Chat connections check they are alive with one lightweight task per
  connection instead of a new background thread per notification.

## Scope and limitations

Create clip captures the live broadcast, not your position in a rewind, and
Edit opens Twitch's editor; there is no in-app editor or clipping from VoDs.
The local rewind buffer works only with the default player and does not keep
replay chat. Spoiler Shield does not cover share links or chat, and a shield
added during playback reaches the media notification only when the next stream
starts. Google Cast remains experimental and off by default. New text falls
back to English where not yet translated.

## Upgrading

Version 1.6.0 uses version code 18 and database version 36, unchanged from
1.5.2. Install the official signed APK over official 1.5.2 to retain accounts,
settings, Stats, bookmarks and downloads. Debug builds use a separate
application ID.

See the [APK verification guide](https://github.com/tzii/ThystTV/blob/master/docs/APK_VERIFICATION.md)
for checksum and official signing-certificate verification.


# ThystTV 1.5.2

ThystTV 1.5.2 adds chat swipes and optional extended zoom with dragging, and fixes
restored-player startup, PiP Audio only timing and mini-player sizing.

## Gestures

- In full-screen landscape with controls hidden, swipe away from the chat side
  to open sidebar chat, or toward that side to hide sidebar or floating chat.
  Live streams accept the swipe anywhere on the video. On VoDs, clips, downloads
  and live rewind, start just inside the chat-side edge so seek and speed swipes
  retain the rest of the picture. Android's Back-gesture area stays reserved.
  Turn the feature off in Player settings > Gestures if desired.
- Extended zoom is off by default in Player settings > Gestures and requires
  Android 7 or newer. Push a pinch past Fill to magnify a detail under your
  fingers, then drag with one finger to move around. Pinch back to Fill to
  recenter. Double tap keeps its chat action; zoom below Fill is unchanged.
  Magnification clears when leaving full-screen landscape or choosing a display
  mode. While magnified, dragging moves the picture instead of seek, speed,
  volume, brightness or chat swipes.
- The gesture guide scrolls on short landscape screens so every row is reachable.

## Player fixes

- Restored players avoid duplicate loads and lost starts after process death,
  activity recreation, or leaving while a source is still loading.
- A restored player recognizes media retained by its service, so the first exit
  honors pause/background-audio settings even when offline.
- A PiP Audio only tap during startup waits until playback can switch to audio,
  then applies once. Expanding PiP before the pending action applies cancels it.
- The in-app mini-player keeps a 16:9 viewport and uniform scaling on landscape
  phones, foldables and tablets, with no device-shaped empty bands or clipping
  on wide phones. Other source ratios retain normal Fit letterboxing.

## Scope and limitations

Google Cast remains experimental and off by default; its live/clip and local-only
VoD behavior is unchanged. New gesture text falls back to English where not yet
translated. Rare pre-existing edges remain: a third finger during a pinch can
freeze it until another finger lifts; a failed fresh load may need closing and
reopening; recreating the player during a narrow startup window can fall back
from an explicit VoD timestamp to the saved position. Physical Cast/TV and older
Android behavior still need their device matrices.

## Upgrading

Version 1.5.2 uses version code 17 and database version 36, unchanged from 1.5.1.
Install the official signed APK over official 1.5.1 to retain accounts, settings,
Stats, bookmarks and downloads. Debug builds use a separate application ID.

See the [APK verification guide](https://github.com/tzii/ThystTV/blob/master/docs/APK_VERIFICATION.md)
for checksum and official signing-certificate verification.


# ThystTV 1.5.1

ThystTV 1.5.1 fixes live casting to Google TV and resuming VoDs at their saved
position, and adds a way to stop casting from a VoD.

## Player

- VoDs and downloads resume at their saved position again instead of restarting
  at 0:00. Explicit link timestamps still win.
- Changing quality on a live stream starts at the live edge, so the new playlist
  can't begin outside its own window.

## Experimental Cast

- Live casting now works on Chromecast with Google TV. The receiver gets a
  playlist it can load, matching the phone's chosen quality, or the best one on
  Auto. Streams with no receiver-compatible variant (for example HEVC or AV1
  only) keep playing on the phone with a message.
- VoDs play only on the phone, because Twitch's VoD servers refuse receivers.
  Opening a VoD while casting offers "Stop casting and play here", which ends
  the Cast session and plays the VoD on the phone. Downloads keep asking you to
  stop casting first.
- Quality can't be changed while casting.

Live casting, clips, live switching and disconnecting were checked on a
Chromecast with Google TV using development builds. The final receiver start
fixes and "Stop casting and play here" have not yet been checked on a receiver.

## Upgrading

Version 1.5.1 uses version code 16 and database version 36, unchanged from
1.5.0. Install the official signed APK over official 1.5.0 to retain local
data; debug builds use a separate application ID. New messages are in English
for now.

See the [APK verification guide](https://github.com/tzii/ThystTV/blob/master/docs/APK_VERIFICATION.md)
for checksum and official signing-certificate verification.

# ThystTV 1.5.0

ThystTV 1.5.0 adds VoD seek previews, optional chat in picture-in-picture,
bounded playback recovery and experimental Google Cast. It also improves busy
chat handling and enlarged-text navigation.

## Player

- Drag the seek bar on a finished online VoD to see storyboard thumbnails and
  timestamps when Twitch provides them.
- The live-rewind button is also available in the maximized portrait player.
- Live streams automatically retry short network drops or stalls, up to three
  attempts with at most a minute waiting for connectivity. Recovery eventually
  stops and asks for Play instead of retrying forever.
- Background VoDs and clips retry transient network failures at most five times
  with increasing delays, then stop. Permanent media errors stay visible.
- Chat in picture-in-picture is optional and off by default. Enter PiP from a
  portrait live stream with visible chat to keep read-only messages below video.
  Other layouts and VoDs retain video-only PiP.
- Media3 is updated to 1.11.1. VoD replay chat resumes with ready playback.

## Experimental Cast

Enable Google Cast in Player settings and reopen playback to send online video
to a receiver on the same network. Cast is off by default and requires Google
Play services. Downloads stay local; the receiver fetches video directly without
the phone's proxy or custom HTTP headers. Receiver compatibility and playback
have not been verified on physical hardware.

Keep casting after closing the app is a separate option, also off by default.
Normally app exit stops casting. With this option enabled and receiver media
loaded, backing out or removing the task leaves receiver playback and its media
notification active. Reopening the app does not restore that session's player
screen; starting another stream replaces the receiver media. Android service
retention and notification control still need a real-receiver check.

## Chat, sign-in and navigation

- Busy chats batch list changes and use direct emote and 7TV user lookups. Late
  emote results cannot replace a newer message in a reused row.
- Android TV offers phone sign-in using a QR or activation code; browser sign-in
  remains available. Authenticated sign-in and physical TV behavior remain
  unverified for this release.
- Saved and Search tabs and channel-profile actions remain readable at 200%
  text size. Closing players no longer races system-bar updates, and Channel
  Points uses the current balance query.

## Performance and upgrading

Release builds include generated startup/navigation profiles. The unused Glide
dependency and its image-library preference are removed. Real-device startup
gains have not been measured.

Version 1.5.0 uses version code 15 and database version 36, unchanged from 1.4.0.
Install the official signed APK over official 1.4.0 to retain local data; debug
builds use a separate application ID.

Updater downloads require a fresh attempt after Android kills the app process.
New settings and messages are in English for now.

See the [APK verification guide](https://github.com/tzii/ThystTV/blob/master/docs/APK_VERIFICATION.md)
for checksum and official signing-certificate verification.

# ThystTV 1.4.0

ThystTV 1.4.0 adds live rewind, free pinch zoom, Channel Points rewards, a
half-folded layout for foldables and an optional spoiler-free mode for VoDs. It
plays the exact quality you pick and makes live notifications more reliable.

## Player

- Rewind a live stream to the beginning or the last 30 seconds, minute or five
  minutes of its recording. Open More → Rewind live stream, or tap ⏪ next to
  volume in landscape full screen. Replay chat follows along, and Go live returns
  to the stream. Faster playback drops back to 1x once it catches up.
- Pinch in landscape to any zoom between Fit and Fill. The zoom is kept across
  streams and VoDs, More → Display mode shows it, and choosing Fit clears it.
- Qualities keep their exact resolution, frame rate, codec and bitrate. Two
  1080p60 encodes stay distinct, and a saved choice no longer drops to a lower
  resolution on a higher-bitrate channel. Portrait variants are hidden, and clips
  can offer HEVC/AV1 when the codec setting allows it.
- A separate default quality for metered Wi-Fi such as hotspots and data caps. It
  follows the mobile-data default until you change it.
- Spoiler-free VoDs (Settings → Player settings, off by default) hides the seek
  bar, length, game chapter times and watched progress of VoDs and downloads, so
  a VoD's length does not reveal how many games were played. Seeking still works.
- On a half-open foldable, the full-screen player keeps video off the hinge. Fold
  it like a laptop to watch above the hinge with chat below; floating chat docks
  there and floats again when you unfold, unless you changed the chat mode while
  folded. Fold it like a book to see video and
  chat side by side while chat is showing. Settings → Player settings →
  Half-folded layout turns it off.
- The gesture guide no longer opens inside picture-in-picture.

## Chat and notifications

- Redeem a channel's custom Channel Points rewards from chat after an explicit
  "Spend N points" confirmation. An uncertain result is shown as such and never
  retried automatically.
- Live notifications ask Twitch once per poll and keep respecting each channel's
  notification setting when the main request fails. They do not repeat alerts
  after failed or offline polls, and they retry soon after a failure.

## Fixes

- Settings drag lists keep the order shown on screen after a fast drag.
- Closed live players no longer stay in memory while signed in.
- Search releases its pager and tab connections when its view closes.
- Settings screens no longer remain in memory after predictive back transitions.
- Rounded corners, less rounded corners and square corners now follow the
  selected theme setting correctly.

## Settings and updates

- Settings are grouped into Appearance, Watching, Network & account and System &
  About, with icons and summaries. Search also finds settings inside categories.
- Settings transitions follow the predictive back gesture.
- Update dialogs and the Changelog use Material 3 layouts, readable Markdown
  release notes and actions that stay reachable at large text sizes.

## Upgrading and limitations

Install the official signed APK over the existing official app to retain accounts,
settings, Stats, bookmarks and downloads. This update migrates the database to
version 36, adding two download columns; installing an older version afterward is
not supported. Debug builds use a separate app ID and do not verify the official
upgrade path.

Live rewind plays Twitch's own recording of the broadcast. It needs a channel that
saves past broadcasts, and availability and delay depend on Twitch. With
spoiler-free VoDs on, the media notification and lock screen can still show a
VoD's length. The half-folded layout needs a device that reports its hinge to
apps, and split-screen windows keep the normal layout. Notifications still check
every 15 minutes, subject to Android battery limits. New settings and messages
are in English for now.

Updater downloads still require a fresh attempt after Android kills the app process.

See the [APK verification guide](https://github.com/tzii/ThystTV/blob/master/docs/APK_VERIFICATION.md)
for checksum and official signing-certificate verification.

# ThystTV 1.3.1

ThystTV 1.3.1 adds Android TV remote navigation, improves large-screen gesture
feedback, and fixes Following cleanup, bookmarks and chat metadata.

## Android TV and large screens

- Use the D-pad to move between navigation items, browse lists and tabs, and reach
  Stats controls with visible focus.
- Reveal and operate player controls with the remote, including quality, speed,
  volume and More. Closing a popup restores player focus.
- Focused tabs and channel headers stay visible. Channel profiles collapse to leave
  room for content while keeping the toolbar and tabs available.
- Brightness and volume gesture indicators are larger on wide video surfaces and
  adapt to short or resized windows.
- Playback-speed labels avoid long decimal values.

## Fixes and translations

- Following releases destroyed pager and list views, adapters and observers.
- Refreshing bookmarks preserves their saved identity and updates metadata and art.
- Growing VoDs keep saved positions beyond an outdated duration. Cached or missing
  artwork no longer causes an automatic restart; explicit timestamps still win.
- Local follow status works when an account ID remains without usable API tokens.
- Chat profiles use the correct viewer for follow-date lookup where permissions
  allow it. Failed permission checks still allow the profile to open.
- Chat-color responses are handled on HttpEngine and legacy Cronet.
- Updated compatible German, Japanese, Spanish and Russian translations.

## Upgrading and limitations

Install the official signed APK over the existing official app to retain accounts,
settings, Stats, bookmarks and downloads. This update adds no database migration.
Debug builds use a separate app ID and do not verify the official upgrade path.

TV support adds remote navigation to the existing interface. It is not a dedicated
television layout. Automated view tests and Android TV emulator checks cover focus
and navigation; physical TV/OEM remote and codec compatibility remain unverified.

Updater downloads still require a fresh attempt after Android kills the app process.

See the [APK verification guide](https://github.com/tzii/ThystTV/blob/master/docs/APK_VERIFICATION.md)
for checksum and official signing-certificate verification.

# ThystTV 1.3.0

## Player and viewing

- Consistent Quality, Speed, Stream volume and More overlays with fixed headers and reachable options.
- Fit/Fill/Stretch landscape display modes, pinch feedback, a gesture guide and improved tablet mini-player sizing.
- Stable Quality gear through rotation and clearer brightness, device-volume and stream-volume feedback.
- Closed players release their landscape system-bar listener.
- Completed saved videos restart at zero; unfinished positions and explicit timestamps stay respected.
- Legacy headset previous/next controls seek once per press.

## Discovery, chat and Stats

- Live status and stream entry points in channel search and profiles.
- Responsive high-speed VoD chat replay, including downloaded chat.
- Correct followed-channel paging and native Twitch emote autocomplete refresh.
- Destination-host labels for social links and compact Markdown heading support.
- Compact Stats cards, readable chart scales and smoother range changes.

## Updates and appearance

- Clear update metadata and release notes, fixed actions and live window resizing.
- Shared download and installer state survives screen pauses/recreation while the process remains alive.
- Cancel/retry/browser recovery, install-permission guidance and private session-specific installer callbacks.
- Refreshed adaptive/themed/legacy gem icon and restored localized text.

## Upgrade notes

Landscape display settings migrate automatically to Fit/Fill/Stretch; no database schema migration is added.
Updater downloads do not resume after process death. Cronet/HttpEngine may report only final progress.
New updater captions use English fallback where translations are unavailable.
For unfinished downloads originally started on 1.2.0, delete and restart those downloads.

# ThystTV 1.2.1

ThystTV 1.2.1 is a focused compatibility and reliability release.

## Compatibility fixes

- Bookmark expiry now follows Twitch's current retention policy: 7 days for regular accounts, 14 days for Affiliates, and 60 days for Partner/Prime/Turbo accounts.
- Stream results with missing broadcaster identity are filtered before display.
- Chat subscription, gift, and raid events without text keep their event metadata.
- Twitch GraphQL and playback-token requests use the canonical endpoint.
- Downloaded video thumbnails update correctly after moving files.

## Bookmarks and downloads

- Saved bookmarks and the Downloads tab stay reachable offline; metadata refreshes are deferred instead of blocking access.
- Bookmark expiry estimates for regular accounts now use 7-day retention (display and sorting only).
- Partial downloads include the HLS segment overlapping the requested start time.
- 7TV channel emotes load via the emote-set endpoint fallback.

## Release verification

- Signed releases are verified by APK checksum and official signing certificate before install (see the APK verification guide).

# ThystTV 1.2.0

ThystTV 1.2.0 is the first major milestone release for the fork. It brings the app closer to a complete ThystTV experience with player polish, local stats improvements, a ThystTV-owned updater, bundled changelog support, refreshed project docs, and release automation.

## Player and controls

- Added a custom fullscreen quality picker with clearer video quality, audio-only, and chat-only controls.
- Fixed the landscape audio-only/manual-quality edge case that could collapse the quality list to only Auto and utility modes.
- Improved fullscreen playback speed controls and gesture feedback.
- Made VoD scrubbing duration-aware so long videos are easier to navigate.
- Cleaned up minimized player presentation on wide aspect ratios.

## Updater and changelog

- Update checks now use ThystTV GitHub releases by default.
- Release notes render in the updater and changelog screens.
- APK downloads show progress before the install handoff.
- A bundled changelog is available when network release data cannot be loaded.

## Stats and layout

- Added stats filters for 7 days, 30 days, and all time.
- Polished stats range controls.
- Improved layout behavior for phones, tablets, and wider screens.

## Stability and upstream sync

- Included a focused Media3/ExoPlayer rollback from upstream Xtra as a fix candidate for the player crash regression reported in issue #5.
- Included or adapted upstream Xtra fixes for strings, stream download quality, ProGuard, unraid message handling, and updater download progress.
- Deferred broad upstream player rewrites, Hilt removal, generated query churn, network refactors, and repo-wide rename churn until after 1.2.

## Thanks

Thanks to @Bijman for opening issue #5 and providing LogFox captures for the random player crash regression. Those logs helped narrow the regression window and guided the focused Media3/ExoPlayer rollback in this release.

Thanks also to the user who reported the landscape quality-dialog regression before release.
