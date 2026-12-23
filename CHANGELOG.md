# Changelog

All notable changes to ThystTV should be documented here.

## [Unreleased]

## [1.9.0] - 2026-12-23

### Added
- Rewinding with the **Local rewind buffer** shows the channel's chat of that moment and follows seeking, pause and speed. Deleted messages and messages from banned viewers are left out.
- A **Drops** page in the three-dot menu for signed-in viewers: progress for each reward, a manual Claim button and a link to connect the game account. Nothing is claimed automatically, and ThystTV reports no watch time for it.
- Pinned channels at the top of Following → Channels, stored on the device for each account.
- **Most watched by me** sorting in Following → Live and Following → Channels, from the local viewing statistics. Following → Live has a sort bar.
- Settings → Chat → Messages can hide chat by username, or by word or phrase, and can delay live chat by 0 to 30 seconds. All three start off.
- **Allow upside-down portrait** in Settings → UI, off by default.
- The VoD seek bar marks the parts Twitch muted in red.

### Changed
- The Chapters button in the VoD player has a visible label and a larger touch target.
- Lists leave room below their last item while the mini-player covers a bottom corner. With free positioning off, flinging the mini-player down closes it.
- The playlist proxy setting says what the provider receives before it is turned on. An HTTP proxy configured for media playlists is used only during a detected ad break, and playback retries directly if the proxy fails.

### Fixed
- With **Keep casting after exit** on, ending the session from the receiver or the system Cast controls no longer starts playback on the phone.
- A prediction Twitch didn't confirm stays locked to its amount when a retry is refused for the balance or the maximum.
- Recent chat loads once per channel, loads again after a connection lost while loading, and no longer shows the previous channel's history after a switch.
- Leaving fullscreen no longer changes the orientation of another stream opened during the minimize animation.
- Older clips no longer crash the app when the saved or default quality isn't one of the clip's own qualities.
- Tapping the title in the player opens the whole title instead of a message that Android cut to two lines. It now also works on VoDs and clips, and long titles no longer shrink to tiny text.
- VoD chat continues after a failed request instead of stopping until you seek, and chat keeps following when you rewind a live stream through its recording.

### Release metadata
- Version 1.9.0 uses version code 25 and keeps database version 36. See the [release notes](docs/release-notes/1.9.0.md) for limitations and upgrade guidance.

## [1.8.2] - 2026-12-20

### Added
- Optional **Alternating chat backgrounds** under Settings → Chat → Appearance for live chat and VoD replay. Existing highlights and floating chat stay unchanged ([discussion #112](https://github.com/tzii/ThystTV/discussions/112)).

### Changed
- The stream and video player type dialogs explain that their values are sent to Twitch for playback access and leave the device player unchanged ([discussion #11](https://github.com/tzii/ThystTV/discussions/11)).

### Fixed
- Animated 7TV name paints now clip to the username letters instead of drawing an opaque block over the name and adjacent message in chat and user message history ([#168](https://github.com/tzii/ThystTV/issues/168)).

### Release metadata
- Version 1.8.2 uses version code 24 and keeps database version 36. See the [release notes](docs/release-notes/1.8.2.md) for upgrade guidance.

## [1.8.1] - 2026-12-17

### Added
- Android TV navigation rail has a local, account-scoped **Resume** (Continue Watching) shortcut for the default Media3 player, without titles, thumbnails, or spoiler-revealing progress.

### Fixed
- Stream volume controls now show the active volume level icon and TalkBack state, preserve exact slider levels across mute/unmute, touch drags, and cold reopen without flashing 100%, and anchor **More → Stream volume** near the player menu when the quick button is hidden (#164).
- **More → Quality** stays open until stream quality options finish loading.
- Twitch VoD resume sync respects saved progress and explicit `?t=` links (including `?t=0`), defers late TV prompts behind open menus or dialogs, handles transient 30-second HLS startup durations without suppressing prompts or clamping writes, and clears failed VoD deep links so later links still open.
- Switching accounts or discarding a foreign Android TV resume player closes stale playback sessions cleanly without leaking progress or background audio.

### Release metadata
- Version 1.8.1 uses version code 23 and keeps database version 36. See the [release notes](docs/release-notes/1.8.1.md) for limitations and upgrade guidance.

## [1.8.0] - 2026-12-11

### Added
- Android TV has a launcher banner, a navigation rail, remote playback shortcuts and a live channel switcher. Press Guide or Channel Up/Down while watching live to browse followed channels.
- Signed-in viewers can opt in to resume online VoDs from Twitch. Sending progress back to Twitch requires a second switch. Both options start off.
- A Channel tab groups Twitch, 7TV, BetterTTV and FrankerFaceZ emotes for the current channel.

### Changed
- Auto-switch on network change replaces Data saver. Live streams and online VoDs follow Wi-Fi, metered Wi-Fi and mobile data defaults until you choose a quality manually. You can turn switching off.
- Chat suggests emotes after `:` and chatters after `@`. Equally good emote matches favor the current channel.
- Following gives signed-out viewers a hint when they have no follows. The ad playlist setting explains when the HTTP proxy applies.

### Fixed
- Live uptime resumes after backgrounding and stays hidden after a broadcast ends.
- VoDs stay paused across quality changes on the platform player. A Chat only preset falls back to Audio only for VoDs, and network changes keep video playing in picture-in-picture.
- Downloaded chat handles missing emote data and cheer tiers more reliably.
- Popular and Games leave space for the status bar. TV Settings leaves more room at screen edges.
- The Android TV sign-in steps said to return to "Xtra"; they now say ThystTV, in every language.

### Release metadata
- Version 1.8.0 uses version code 22 and keeps database version 36. See the [release notes](docs/release-notes/1.8.0.md) for limitations and upgrade guidance.

## [1.7.2] - 2026-12-01

### Added
- Vote in chat polls and predictions from the chat cards (#129). While a poll is open, each choice is a button: one tap casts the free vote, then the card shows each choice's bar and share and a check on yours, and a trophy on the winner once the poll ends. While a prediction is open, an outcome opens a sheet with the Channel Points balance, 10, 100, 1,000 or a custom amount and a "Predict <amount>" button; afterwards the card says what you predicted and locks the other outcome. Without a Twitch web sign-in, the cards show results with "Sign in to vote".
- Predictions re-read the balance, check the 10-point minimum and confirm the session is current before spending, and save the spend's transaction ID before sending. An unconfirmed prediction is never re-sent on its own: "Try again" reuses the same outcome, amount and ID, so it isn't spent twice, also after a channel switch, a sign-in restart or Android closing the app in the background.
- While casting, the media notification has a Stop casting button (also in the media controls on Android 13+ lock screens and in the shade). With a Cast session and no player open, a "Casting to <device>" strip above the bottom bar shows the channel and title; its Stop and its Cast dialog's Stop casting and Disconnect stop the TV.
- The app builds in two versions with the same application ID: `full` (GitHub Releases, which Obtainium also installs) with Google Cast, ML Kit chat translation, Cronet from Play services and the in-app updater, and `foss`, meant for F-Droid, without any Google library or the updater. A draft F-Droid recipe is in `docs/fdroid/`.

### Changed
- Signed in, chat history comes from Twitch's own GraphQL `recentChatMessages` instead of recent-messages.robotty.de (upstream Xtra `0804ce1bf`). It is on by default; Twitch's history has no sub, raid or other user notices and no timeout, ban, chat-cleared or deleted-message notices, so turning off Settings → Chat → Messages → "Load recent messages from Twitch when signed in" brings the third-party history back. Signed out, or when Twitch's history can't be loaded, the third-party service is still used (an empty Twitch history is kept), and the Recent message limit applies to both.
- Stop casting in the notification and in Settings now ends the session without handing the stream to the phone, and closes the open player instead of restarting it, also after process death.
- A download opened while casting offers "Stop casting and play here" like a VoD instead of a "disconnect first" message.
- Chat poll and prediction cards have a solid background instead of a see-through one, so messages no longer show through their text and buttons.
- Release APKs no longer carry AGP's dependency-info signing block or `META-INF/version-control-info.textproto`.

### Fixed
- With Settings → Theme → "Change based on device theme" on, the sign-in screen re-colors when the system dark mode changes while it is open, keeping the Twitch web session, typed text and 2FA progress (#118). The open Twitch page keeps its colors until its next load.
- A saved Cronet network library falls back to OkHttp where no Cronet provider exists: at app start in the foss build, and after a settings restore on a device without Play services. Requests used to fail.
- The release workflow runs the unit-test tasks that exist (`testFullDebugUnitTest`, `testFossDebugUnitTest`).
- Entering picture-in-picture closes the Channel Points rewards dialog and the prediction sheet, as it already closed the message menus, instead of showing them in the small window.

### Release metadata
- Version 1.7.2 uses version code 21 and retains database version 36. Scope, residual limitations and upgrade guidance: `docs/release-notes/1.7.2.md`.

## [1.7.1] - 2026-11-28

### Changed
- Floating chat is redesigned. It sits on a rounded card that stays dark over video in every theme, and its new Aa button switches between Clear (only the text, outlined so it stays readable on any picture), Shade and Solid, three text sizes and bold text, without reconnecting chat. The Settings slider still sets any opacity in between; a chat without a saved opacity now starts on Shade (an already-saved 0 stays Clear).
- Move floating chat directly from its top drag bar (or by its header while the player controls show); a tap on the bar or between the header buttons still reaches the chat underneath, and dragging from a side edge moves the card instead of triggering system back. The corner resize grip appears while the player controls show (an active resize finishes even if the controls hide) and sits just above the message box when it is open. The card moves 1:1 under your finger, stays clamped inside cutouts, system bars and the keyboard, stays exactly where you drop it, and is never moved or hidden by the player controls. Quality, Speed and More draw in front of the card, and it fades back during brightness, volume, seek and speed sliders. Position and size are remembered per channel with a last-used fallback, and positions saved by 1.7.0 carry over.
- New floating chat options in Aa and Settings → Chat: Fade old messages (lines fade 10 seconds after they arrive and come back with the controls) and Reply bar (a message box that stays open). Without the reply bar, the header's keyboard button opens the box for one message. New messages slide in instead of jumping.
- Following → Live reloads by itself every two minutes while on screen and right away when you come back to an older list so ended streams leave the list without a pull to refresh (#128). The reload is quiet, preserves scroll position unless at the top, and waits while offline instead of emptying the list.
- Updated German translation from upstream Xtra.

### Fixed
- Floating chat no longer catches taps with an invisible drag bar along its top while the player controls are hidden.
- Floating chat hides in picture-in-picture instead of covering the small video, and comes back afterwards.
- Changing floating chat's look no longer reconnects chat or clears its history.
- Hide chat in the player's More menu now hides floating chat too, instead of leaving the card on screen.
- Taps on chat poll and prediction cards and on the room status banner no longer open the menu of the message behind them; their close buttons still work (#129).
- `/timeout` sent through Helix now sends durations in seconds instead of turning them into permanent bans, and rejects invalid durations with a notice.
- Rewind live stream → Watch from beginning starts at the beginning instead of near the live edge, including after a restart.
- A VoD that rebuffers no longer brings hidden controls back up.
- The Display mode dialog closes with Cancel instead of No.
- Lifting either finger of a pinch commits it even with a third finger down; a pinch fades the controls out like seek and speed do; and a player shorter than 94 dp shows the seek track without clipping its caption (#121).
- A clip download with chat finishes with the chat it saved when the clip's VoD was deleted instead of staying "Downloading"; other chat failures leave the download resumable (#117).
- Restoring a settings backup is no longer undone by the next settings change (#120).

### Release metadata
- Version 1.7.1 uses version code 20 and retains database version 36. Scope, residual limitations and upgrade guidance: `docs/release-notes/1.7.1.md`.

## [1.7.0] - 2026-11-21

### Changed
- Gesture feedback has a Material 3 Expressive look with no extra text. Brightness and volume show a vertical slider at the edge you swipe, in small windows too. Seek, speed and zoom show a slider at the top of the video with the change (`+1:25`, `1.50x`, `Fill`) and a dot where you started; a seek's handle shows where in the VoD it lands, a small caption under it shows the target time and the VoD's length (`24:00 / 3:12:45`), and returning to the start reads "Cancel". Icons follow the level, the feedback springs in, and the colors follow the app accent while staying dark over video in every theme.
- New setting, Gesture indicator: "Number in the center" shows every gesture as one clean number in the middle of the video instead, with the target time and the VoD's length under a seek and the icon above brightness and volume. Spoiler-free VoDs show the target time only, in both styles.
- Seek swipes are precise for small corrections and speed up the further you drag: a short drag moves a few seconds, a swipe across a landscape phone about an hour, the same on every long VoD. A short video spreads over the full width.
- Brightness and volume swipes follow your finger smoothly and change one percent at a time. Volume used to jump between the device's few volume steps and needed a whole step of travel before it moved.
- Seek and speed swipes need a clearly sideways drag before they start. A tap that slides, a diagonal swipe or a vertical swipe that starts with a wobble no longer seeks. Dragging back to where you started returns exactly to the starting position or speed.
- With gesture haptics on, the player ticks through volume steps, brightness, speed quarters and seek intervals that stay evenly spaced as a seek speeds up. It clicks when you return to a seek's start or a pinch snaps, and bumps at the end of each range.
- Settings has a Spoilers screen under Watching that holds Spoiler Shield (moved from UI) and Spoiler-free VODs (moved from Player > Videos). The local rewind buffer moved to a new Live section in Player settings. Saved values and backups are unchanged.
- Settings search also matches the section a setting sits in, so "spoiler" finds Spoiler Shield's options, and results show that section next to the screen name.

### Fixed
- With the side chat open on a landscape phone, brightness and volume show their side sliders instead of a bar at the top of the video.
- A camera cutout no longer puts the brightness and volume sliders at different distances from their screen edges. With "draw behind cutouts" on, the brightness slider stays clear of the camera, and vertical brightness/volume swipes near a camera cutout no longer hit a wide deadzone.
- In right-to-left languages, brightness and volume feedback appears on the half of the screen you swipe instead of the opposite side.
- Portrait live-player controls use one bottom row with compact uptime/viewer indicators and centered play/pause. Extra enabled buttons and large text use horizontal overflow instead of lifting the controls into a second row.
- `clips.twitch.tv` links open the clip with its channel name, chat replay and Watch full video again; the app passed that link's request headers in the wrong order. `clips.twitch.tv/embed?clip=` player links open their clip too.
- Chat reconnects after a long stretch of bad signal. Chat, channel points, polls and 7TV updates used to stop for good after about 20 seconds of failed attempts when Android still reported the network as working, until you reopened the player. They now keep retrying, waiting longer each time up to 30 seconds. Each attempt times out after 10 seconds to connect and 15 to complete the handshake, instead of waiting for minutes, and an outage shows one disconnect line instead of one per attempt.
- A chat connection that dies without closing is noticed after one quiet minute instead of four and a half.
- A chat connection that closes right after opening, as after a rejected sign-in, now waits longer before each new attempt instead of reconnecting every second. Only a connection that stayed up for 10 seconds makes the next retry quick again.
- A live download with "Download chat" closes its chat connection when the download ends. It used to reconnect and keep running in the background until the app was closed.
- Leaving sign-in to get a code from an authenticator, SMS or email app no longer loses it. Going back with the ThystTV icon closed the sign-in screen, because the icon opened the main screen in a way that closed everything above it. The icon now returns to whatever was open, as in most apps, including Settings.
- Sign-in also survives folding, resizing in split screen and dark mode changes. If Android closes the app in the background, the restarted sign-in keeps the Twitch web session it had begun.
- On wide windows, opening a Settings search result now marks its section in the list at once instead of leaving the previous one marked.
- Stop an existing Cast session from the top of Settings, including after closing the player. The VoD “Stop casting and play here” offer remains available.
- Clip downloads keep their known duration from channel/category lists and the player. Unknown lengths are hidden instead of shown as 00:00, and missing source offsets no longer show negative Start/End labels.
- Downloading a clip with "Download chat" on no longer fails when Twitch hasn't yet reported where the clip sits in its VoD, as for a clip made moments ago. The clip downloads without replay chat. A clip with no VoD at all now finishes as Downloaded instead of staying Pending.

### Release metadata
- Version 1.7.0 uses version code 19 and retains database version 36. Scope, residual limitations and upgrade guidance: `docs/release-notes/1.7.0.md`.

## [1.6.0] - 2026-11-13

### Added
- Spoiler Shield (#78): long-press a stream, or use the ⋮ menu on a VoD or clip, to hide titles and previews for its channel or category, until removed or for 24 hours, 3 days or 7 days, with an eye button to reveal one item. Add or remove channels and categories in Settings > UI. It also covers bookmarks, downloads, team cards, the channel page title, the player title and live notifications.
- Live rewind offers "Watch last 3 minutes" (#79). Like the other presets, it plays the broadcast's recording.
- Local rewind buffer, off by default in Player settings > Videos. It saves the live video you're watching (250 MB to 2 GB) so a rewind works even when the broadcast has no recording. It uses the default player, needs 1 GB of free storage, and is deleted shortly after you leave the stream.
- Create clip in the live player's More menu (#79) lets you set a title and a length of 5 to 60 seconds, captures the live broadcast through Twitch, confirms it was saved, then offers Watch clip, Copy link, Share and Edit on Twitch (#98). Watch clip plays the new clip in ThystTV in place of the live stream. A direct player button can be turned on in Player buttons settings, and Android TV works by approving a code on another device. Accounts signed in before this version are asked to grant the permission once, and cancelling keeps their sign-in.
- On windows at least 840dp wide (tablets, unfolded foldables, landscape phones), Settings shows the sections list beside the open section instead of stretching every row across the screen (#97).

### Changed
- Granting a new permission no longer signs you out first. The current sign-in stays until the new one is confirmed, cancelling changes nothing, and the app restarts only if the account changed. The older token is revoked afterward.
- Sign-in requests now cancel the underlying network request and give up after 20 seconds on every network library, so a stalled connection can't hold a sign-in screen open.
- Chat connections check they are alive with one lightweight task per connection instead of starting a new background thread for each channel-points, poll, prediction or EventSub notification. Reconnect timing is unchanged.
- Download progress is a small label and a thin bar in the corner of the picture instead of large text across the whole card, and the dates wrap instead of overlapping on narrow cards (#96).

### Fixed
- Poll and prediction countdowns show the real time left after the phone has slept, and channel points no longer report a burst of missed watch minutes on wake.
- Raid, poll and prediction cards stay up when the chat screen is rebuilt, for example after switching dark mode, and a lock or result hides 20 seconds after it arrives.
- The chat-mode banner (emote-only, slow mode and so on) stays up for its full five seconds when the modes change again while it is showing.
- Download cards reused while scrolling no longer show another download's dates, title or Start/End labels (#96).

### Release metadata
- Version 1.6.0 uses version code 18 and retains database version 36. Scope, residual limitations and upgrade guidance: `docs/release-notes/1.6.0.md`.

## [1.5.2] - 2026-10-31

### Added
- In full-screen landscape, swipe away from the chat side to show sidebar chat or toward it to hide side/floating chat (#72). Live accepts the swipe anywhere; seekable media uses a strip just inside the chat-side edge, preserving seek/speed swipes and system Back. Disable it in Player settings > Gestures if desired.
- Optional Extended zoom (#73), off by default in Player settings > Gestures on Android 7+. Pinch beyond Fill to magnify a detail under your fingers and drag with one finger while magnified; pinch back to Fill to recenter. Double tap still toggles chat, and zoom below Fill is unchanged. Magnification clears on leaving full-screen landscape or choosing a display mode.

### Fixed
- Restored players avoid duplicate/lost starts and recognize retained service media, including offline background pause/audio-only behavior (#71).
- A PiP Audio only tap during startup waits for a usable source and applies once; expanding PiP before it applies cancels the pending action (#71).
- The mini-player uses a 16:9 viewport and uniform scale on landscape phones, foldables and tablets, preserving normal Fit bars for other source ratios (#81).
- The gesture guide scrolls so every row remains reachable on short landscape screens.

### Release metadata
- Version 1.5.2 uses version code 17 and retains database version 36. Scope, residual limitations and upgrade guidance: `docs/release-notes/1.5.2.md`.

## [1.5.1] - 2026-10-27

### Added
- Opening a VoD while casting offers "Stop casting and play here", which ends the Cast session and plays the VoD on the phone. Downloads still ask you to stop casting first.

### Fixed
- Live casting works on Chromecast with Google TV: the receiver gets a variant playlist it can load, matching the phone's quality (best on Auto). Streams without a receiver-compatible variant keep playing on the phone with a message. VoDs stay on the phone because Twitch's VoD servers refuse receivers, and quality can't be changed while casting.
- VoDs and downloads resume at their saved position again instead of restarting at 0:00.
- Live quality changes start at the live edge.

### Release metadata
- Version 1.5.1 uses version code 16 and retains database version 36. Scope and limitations: `docs/release-notes/1.5.1.md`.

## [1.5.0] - 2026-10-23

### Added
- Finished online VoDs can show storyboard thumbnails and timestamps while dragging the seek bar.
- The live-rewind button is available in the maximized portrait player too, with stream stats below the action row.
- Experimental Google Cast (Player settings, off by default) hands online video to a receiver on the same network. Downloads stay on the phone, and the receiver fetches video directly without the phone's proxy or custom headers. Physical receiver playback remains unverified.
- Optional Chat in picture-in-picture (off by default) keeps read-only live chat beneath the video when PiP starts from the portrait player.
- Live streams reconnect on their own after short network drops or stalls: up to three retries, waiting at most a minute for the connection to return, then a message asks you to press Play.
- Android TV can sign in from your phone: scan the on-screen QR code or enter the code at twitch.tv/activate, then choose Check sign-in. Browser sign-in stays available.
- Keep casting after closing the app (Player settings, off by default) leaves a Cast video playing on the receiver when you close ThystTV; control it from the media notification.

### Changed
- Update Media3 to 1.11.1, adapting session connection permissions and Twitch HLS metadata while preserving the default playback service.
- Release builds include generated startup and local-navigation optimization profiles, with repeatable capture and cold-start benchmarks for validation.
- Busy chats add new messages in short batches and look up emotes and 7TV users directly instead of scanning every emote, so chat scrolls more smoothly.

### Removed
- The unused Glide image library and its Chat → Image library setting. Emotes and badges already loaded with Coil, so the APK just drops Glide and its native WebP decoder.

### Fixed
- Hiding or showing the system bars no longer crashes a player that is closing.
- Channel Points use Twitch's current balance query.
- A late-loading emote can no longer show an older message in a reused chat row.
- Chat cleared while the app was in the background no longer leaves the list out of sync when you return.
- VoD replay chat resumes when playback becomes ready.
- Saved and Search tabs and channel-profile actions stay readable at 200% text size.
- A VoD or clip playing in the background no longer retries a broken video forever. It retries network errors up to five times over about a minute, then stops.
- Retained Cast playback is checked before opening downloads or switching player backends after app exit. Rejected starts leave receiver media intact, and phone-local URLs cannot replace a playing receiver source.
- A rejected Cast attempt cannot restore obsolete media after a newer source or transfer takes ownership. Numeric receiver URLs are validated without DNS lookups on the UI thread.

### Release metadata
- Version 1.5.0 uses version code 15 and retains database version 36. Scope and limitations: `docs/release-notes/1.5.0.md`.

## [1.4.0] - 2026-10-13

### Added
- Recording-backed live rewind from More or a full-screen ⏪ button, with replay chat, Go live and a 1x reset when faster playback catches up.
- Free pinch zoom between Fit and Fill in landscape, kept across streams and shown in More → Display mode.
- Channel Points custom reward redemption from chat with an explicit cost confirmation.
- Optional spoiler-free VoDs setting that hides the seek bar, length and watched progress of VoDs and downloads.
- Separate default quality for metered Wi-Fi.
- Half-folded layout for foldables: video above the hinge with chat below in tabletop posture, or video and chat side by side in book posture (Settings → Player settings, on by default).

### Changed
- Qualities keep their exact resolution, frame rate, codec and bitrate in the player, quality menu and downloads. Portrait variants are hidden, and clips can offer HEVC/AV1.
- Live notifications use one live-follows request per poll, cache each channel's notification setting, keep durable deduplication and retry failed polls sooner.
- Group Settings into sections with icons and summaries, index nested settings in search, and follow predictive back gestures.
- Refresh update dialogs and Changelog with Material 3 layouts, Markdown notes and reachable actions at large text sizes.

### Fixed
- Settings drag lists keep the on-screen order after a fast drag.
- The gesture guide no longer opens in picture-in-picture.
- Closed live players are no longer kept in memory by the chat keyboard listener.
- Release Search pager views and tab connections when their view is destroyed.
- Stop closed Settings screens being retained by seekable transitions.
- Apply all three rounded-corner setting choices correctly.

### Release metadata
- Version 1.4.0 uses version code 14 and migrates the database to version 36. Scope and limitations: `docs/release-notes/1.4.0.md`.

## [1.3.1] - 2026-09-30

### Added
- Android TV D-pad navigation and visible focus for browsing, tabs, Stats and player controls.

### Changed
- Larger brightness and volume gesture feedback on wide video surfaces, with compact sizing in short windows.
- Updated compatible German, Japanese, Spanish and Russian translations.

### Fixed
- Keep focused TV tabs and channel headers visible, restore focus after profile collapse, and round playback-speed labels.
- Release Following pager/list views and observers when their views are destroyed.
- Preserve bookmark identity and refreshed metadata, including thumbnail updates.
- Preserve resume positions for growing VoDs and bookmarks whose artwork cannot establish completion.
- Use local follows when an account ID remains without usable API tokens.
- Correct chat profile follow-date fallback and chat-color responses on HttpEngine and legacy Cronet.

### Release metadata
- Version 1.3.1 uses version code 13. Scope and limitations: `docs/release-notes/1.3.1.md`.

## [1.3.0] - 2026-09-11

### Added
- Consistent Quality, Speed, Stream volume and More player overlays with fixed headers and reachable options.
- Canonical Fit/Fill/Stretch landscape display modes, pinch feedback and a playback gesture guide.
- Live status and stream entry points in channel search and profiles.

### Changed
- Improved tablet mini-player sizing, gesture feedback and stable Quality gear behavior through rotation.
- Redesigned compact Stats cards and improved chart scales, range controls and animation interruption.
- Refreshed adaptive, themed and legacy gem launcher artwork.
- Refreshed the update prompt with clear version details, rendered release notes and fixed actions that reflow at large text sizes.
- Shared retained download/installer state across updater entry points, with pause/recreation recovery, cancel/retry and browser fallback.
- Updater dialogs follow host-window resizing and request install permission when needed.

### Fixed
- Restored correctly encoded translations across 13 locales after a source-edit encoding regression.
- Released the landscape system-UI listener when a player closes or its view is destroyed.
- Kept high-speed network/downloaded VoD chat replay responsive and preserved appended followed-channel pages.
- Restored native Twitch autocomplete suggestions and synchronized suggestion snapshots during refresh.
- Restarted completed saved videos at zero while preserving unfinished positions and explicit timestamps.
- Handled unclaimed legacy headset previous/next buttons once per press.
- Rendered compact Markdown headings and displayed destination hosts on channel social links.

### Security
- Replaced exported installer-intent forwarding with a private callback receiver, per-attempt session identity and validated system confirmation handoff.

### Release tooling
- Added native Windows verifier coverage and corrected SDK batch launcher handling.
- Version 1.3.0 uses version code 12. Full scope and upgrade notes: `docs/release-notes/1.3.0.md`.

## [1.2.1] - 2026-08-10

### Fixed
- Bookmark VOD expiry now uses Twitch's current 7-day regular, 14-day Affiliate, and 60-day Partner/Prime/Turbo retention policy (manual ports from upstream Xtra `627d440f` and `15dd7d9e`).
- Stream results with both broadcaster ID and login missing are now filtered before display (manual port from upstream Xtra `cfa61fc8`).
- USERNOTICE chat events without message text now preserve their `msg-id` for subscription, gift, and raid handling (manual port from upstream Xtra `ac0afa3d`).
- Twitch GraphQL and playback-token requests now use the canonical no-trailing-slash endpoint (manual port from upstream Xtra `345cff59`).
- Downloaded video thumbnails now update correctly when moving downloaded files (manual port from upstream Xtra `12a8fac5`).
- Channel point reward cost in chat now uses locale-aware number formatting (manual port from upstream Xtra `12a8fac5`).
- Saved bookmarks and the Downloads tab stay reachable offline while bookmark metadata refreshes are deferred instead of blocking access.
- 7TV channel emotes now load from the referenced `/v3/emote-sets/{setId}` endpoint when the channel response omits or returns an empty embedded set (manual port from upstream Xtra `9c47305f`).
- Partial video downloads now include the HLS segment that overlaps the requested start time (manual port from upstream Xtra `8a8b99c5`).

### Changed
- Bookmark expiry estimates for regular accounts now assume 7-day VOD retention instead of 14 days; this changes bookmark expiry display and sorting only and never deletes Twitch content.

### Release tooling
- Local release builds remain unsigned; signed release candidates are built in CI and promoted to a published release only after exact-byte verification against the release manifest.
- README and website download instructions now point to GitHub Releases with checksum and signing-certificate verification guidance (`docs/APK_VERIFICATION.md`).

## [1.2.0] - 2026-05-08

Major milestone release with the new ThystTV updater/changelog flow, custom quality and speed dialogs, local stats range filters, refreshed README/GitHub Pages assets, release automation, and focused upstream Xtra fixes.

See `docs/release-notes/1.2.0.md`.

## [1.1.6] - 2026-04-19

See `docs/release-notes/1.1.6.md`.

## [1.1.5] - 2026-04-15

See `docs/release-notes/1.1.5.md`.

## [1.1.4] - 2026-04-13

See `docs/release-notes/1.1.4.md`.
