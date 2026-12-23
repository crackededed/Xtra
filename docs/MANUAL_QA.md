# Manual QA Handoff Checklist

Use this checklist for PRs that affect player behavior, UI, layouts, release builds, or visual presentation.

Agents should mark **Required** when a human should test an area. Mark **Completed** only when a real human/device check was actually performed.

## Build Under Test

- Branch:
- Commit:
- APK/build:
- Device/Android version, if actually tested:
- Tester, if actually tested:
- Date, if actually tested:

## Checklist

### 1.9.0 signed upgrade

Emulators covered much of 1.9 with debug builds. These still need a person, on the exact
signed candidate where possible. The sections named here have the full steps.

- [ ] Record the frozen SHA, workflow run, APK checksum and device. Install the exact
  signed full APK (25) over official 1.8.2 (24). Accounts, local progress, bookmarks,
  downloads, chat settings and statistics survive. The chat filters, chat delay and
  upside-down portrait start off, and rotation behaves as before.
- [ ] Cold-start signed in and offline. Check Saved, Bookmarks and Downloads, reconnect
  and retry. Check updater discovery, changelog, cancel and install.
- [ ] Phone player pass: live and VoD playback, stream switching, minimize/restore,
  close/reopen, PiP, background, speed, quality, gestures and floating chat.
- [ ] Local rewind buffer on a real phone, with PiP, background and floating chat. Signed
  in, send a message while rewound.
- [ ] Live chat delay signed in: own messages appear at once, and a message removed by a
  moderator while it waits never shows. Local chat filters in a busy channel.
- [ ] Following signed in with more than 100 follows: "Most watched by me" and pins. On
  Android TV, reach and use the sort bar in Following → Live.
- [ ] Drops on phone, tablet and TV. With a linked game account, claim one earned reward,
  restart the app and check it stays Claimed. **No successful claim has been tested yet.**
- [ ] Receiver stop after leaving ThystTV, on a physical Cast receiver.
- [ ] Prediction retries after a balance refusal, and the HTTP media-playlist proxy during
  a real ad break.
- [ ] Older clips, muted VoD parts, long titles, VoD chapters, reverse portrait and the
  mini-player on a real phone.

### 1.8.2 signed upgrade

- [ ] Record the frozen SHA, workflow run, APK checksum and device. Install
  the exact signed full APK (24) over official 1.8.1 (23). Confirm that accounts,
  local progress, bookmarks, downloads, chat settings and player type values
  survive. Alternating backgrounds should start off.
- [ ] Cold-start signed in and offline. Check Saved, Bookmarks and Downloads,
  reconnect and retry. Check updater discovery, changelog, cancel and install.
- [ ] Complete the chat, playback settings, foldable and TV checks below.

### Chat appearance and Twitch playback settings

- [ ] Check animated 7TV `URL` name paints in live chat, user message history,
  dark and light themes, alternating backgrounds, and floating chat (including
  Clear mode). Paints should clip to username letters and never cover the name
  or adjacent message text.
- [ ] In Settings → Chat → Appearance, check that **Alternating chat backgrounds**
  starts off. Enable it and return to a busy live chat. Check portrait, sidebar,
  light and dark themes, and VoD replay after seeking. Rows should keep their
  shade as history loads or rolls off. Check usernames, links, emotes, mentions,
  first messages, rewards and notices. Toggle floating chat and return. Floating
  chat keeps its own surface. Turn shading off and check recycled rows.
- [ ] Open both player type fields in Playback settings. Verify each dialog
  explains the Twitch request value. Cancel and check both values are unchanged.

### Foldable and TV playback regression checks

- [ ] On a Magic V5, fold and unfold with chat visible and after reconnecting.
  Check the volume icon and mute state, then switch accounts and confirm that
  the VoD prompt and updates follow the current account’s consent. On TV repeat
  the account and reconnect checks using the remote and the Resume shortcut.

### TV Continue Watching (candidate, required)

- [ ] On TV using the default Media3 player with local video positions enabled, watch part of an online VoD with
  known duration, close the player and cold-start. The selected tab still has
  focus. Resume above the rail shows no title, image or progress, including in
  accessibility output. Check all five tabs, overscan and large text.
- [ ] From any tab press Left (Right in RTL), then Select. Also try Up from
  the first tab. Check the local position, then repeat with read-only Twitch
  sync, separate updates and Spoiler Shield. No metadata lookup before Select.
- [ ] While loading, press Back to refocus the selected tab or move into content.
  No late playback or twin player. Try repeated Select, poor connectivity and
  an unavailable VoD. The tab should stay selected and retry should work.
- [ ] Check guest, sign-in, account switch (including back), sign-out, cleared
  positions, disabled position saving, finished, explicit timestamp, live
  rewind, clip, download and no visible tabs. No cross-account shortcut.
- [ ] Use two accounts with different local checkpoints for the same VoD.
  A delayed save or retained source from the outgoing account must not alter
  the new account’s start position. Repeat with a slow controller/playlist,
  restored activity, and Cancel or Back. Clear saved positions or select a
  legacy player while a lookup is pending: no late playback. The shortcut is
  intentionally hidden for platform MediaPlayer and the legacy ExoPlayer
  debug backend; their ordinary browsing and playback resume are unchanged.
- [ ] Verify ordinary phone/tablet layout and deep links; live and VoD playback,
  switching, close/reopen, minimize/restore, background/PiP, speed, quality,
  seek gestures and floating chat. No shortcut during existing playback.

### 1.8.0 signed release candidate

Record the frozen SHA, workflow run, APK SHA-256, devices and results in the
release PR. The merged debug build has a separate package and cannot test the
upgrade. Repeat the affected checks after any candidate change.

- [ ] Upgrade official 1.7.2 to the signed 1.8.0 full APK (code 22). Check
  accounts, settings, Stats, bookmarks, downloads and floating chat positions.
  Cold-start signed in and offline, open Saved, Bookmarks and Downloads, then
  reconnect and retry. Check updater prompts, install permission and cancel.
- [ ] Signed out, both Twitch VoD switches are off and disabled. Sign in, cancel
  the dialog, then enable sync. Check that updates stay off until explicitly
  enabled. Turn sync off and back on, switch accounts, and restore settings
  on a fresh install. No upload permission should carry over to a new opt-in,
  another account or another device.
- [ ] With Twitch at least 15 seconds ahead, check Resume, Dismiss and timeout.
  Tap both buttons directly on a compact phone. Check that they do not
  toggle the player controls and that tapping outside still works.
  Minimize, enter PiP or fold and return while the banner is visible. Check
  spoiler protection and that earlier progress never replaces a later position.
  If a progress update loses its reply, seek backward and close the VoD.
  Check that reopening reads Twitch again and preserves the later timestamp.
  With updates on, verify pause, switching and close on Twitch. Sleep timer,
  clips, offline playback, live rewind and explicit timestamps must stay local.
- [ ] Switch Wi-Fi, metered Wi-Fi and mobile data on live and online VoD.
  Check automatic and manual quality, disabling switching, paused MediaPlayer,
  PiP video, Chat only to Audio only fallback, clips and offline exclusions.
  With the platform MediaPlayer, leave live Chat only for video and for
  Audio only. Confirm playback starts without pressing Play. Repeat with
  a network handoff from Chat only to video.
  Return to a live stream after backgrounding and check uptime, including
  after a broadcast ends.
- [ ] On Android TV check the banner, navigation rail, focus, overscan, remote
  playback keys, Resume and Back, and followed-channel switching with Guide or
  Channel Up/Down. Check protected titles and a single playing stream. Phones
  and tablets should have no rail.
- [ ] Check Channel emotes, ordinary typing, `:emote` and `@name`. Pause and
  resume a download and play offline with emotes and cheers. Check Popular and
  Games insets, signed-out Following with and without local follows, and the
  HTTP proxy hint with and without a configured endpoint.
- [ ] Exercise live and VoD playback, stream switching, rotation, minimize and
  restore, close and reopen, PiP and background audio, speed, quality labels
  after audio/chat-only modes, brightness, volume, seek and zoom gestures, and
  floating chat. Verify the FOSS build omits Google features and the updater.

### 1.8.x VoD progress regression checks (phone and Android TV)

- [ ] With local progress at 100s and Twitch at 600s, open Videos, Bookmarks,
  and a plain shared VoD link in turn. Each should retain local progress and
  offer Resume when read sync is on. Repeat with sync off (local only).
  Links with `?t=0s` or `?tt_medium=share&t=2m` and Clip → Watch Video must use
  the explicit position and trigger neither a Twitch read nor a write.
- [ ] Start with Twitch 15s ahead. Let playback pass the target before pressing
  Resume on TV, or seek past it before tapping on a phone. Playback must not
  rewind. Test TV Back, focus return and timeout, phone Dismiss, PiP, rotation,
  spoiler protection and consent removal before accepting. While a read is
  pending, open More → Volume. Its D-pad focus must stay put. After dismissal
  the offer should appear only if Twitch is still at least 15s ahead.
- [ ] Enable uploads on a test account. Pause at 600s and let the update settle.
  Restore the player's saved task after OS process death (not just rotation).
  Seek back to 300s and close before the new read completes, also while offline.
  The 600s position must survive. Reopen online, verify a fresh read and a
  forward-only update. Switching account must not expose another account's prompt.
- [ ] Also run the shared playback, controls, stream switching, floating chat,
  minimize/restore and close/reopen checks above on the actual candidate.

### 1.7.2 signed release candidate

The 1.7.2 PRs (#141–#150) were checked with unit tests and on the emulator. Their own
sections below are still open on a real device: Network library without Cronet, Chat
history from Twitch, Vote in polls and predictions from chat (never tried on a live
poll or prediction), Stop casting outside the player and the #118 item under Leaving
sign-in for another app. Debug builds do not certify the signed release APK. Record
exact candidate SHA, run ID, APK hash, device and results in the release PR/RC
evidence; adding evidence must not change the frozen source tree.

The first candidate (`5e4a50354`, run 46754577402) was tried on December 2 on a foldable
in landscape: predictions of 1,000 and then 2,222 points on one outcome were placed and
added up on the card. It found three problems, fixed before the next candidate: the
prediction sheet stayed open in picture-in-picture and filled the small window, the
see-through card let chat messages show through its text and buttons, and the sheet's
button read "Try again" while the first try was still on its way.

- [ ] Picture-in-picture with the prediction sheet open, and with the Channel Points
  rewards dialog open: entering PiP closes it and the PiP window shows the video. A
  prediction already sent still reaches the card.
- [ ] Poll and prediction cards are solid in the light, dark, AMOLED and blue themes, also
  with Material 3 turned off, in docked chat and in floating chat over video; no message
  shows through them.
- [ ] Predict: while "Predicting…" shows, the button keeps "Predict <amount>"; "Try again"
  appears only after an unconfirmed answer, and stays while that try is sent again.
- [ ] Upgrade official 1.7.1 with the exact signed 1.7.2/code21 APK; preserve accounts,
  settings, Stats, bookmarks, downloads and saved floating chat positions. Signed-in
  offline cold start: Saved/Bookmarks/Downloads remain usable; restore networking and
  retry.
- [ ] The signed APK is the full version: Settings shows the Cast, chat translation
  (arm64 only) and updater rows, and About mentions built-in update support. (Finding
  the update from an official 1.7.1 with Check for updates can only be checked after
  publication; it is in `RELEASE_PROCESS.md`'s post-publication checks.)
- [ ] Foss release build, as F-Droid will build it (R8 runs only on release builds):
  `assembleFossRelease` from the frozen SHA, signed with the debug key, on an emulator
  or device without the official app (same application ID). It starts, plays live and
  VoD, loads chat with history, minimizes and restores, and has no Cast, translation or
  updater rows; restoring a backup from the full build keeps working (Network library
  without Cronet).
- [ ] Chat history after the upgrade: "Load recent messages from Twitch when signed in"
  is on, history loads from Twitch, and turning it off brings back sub, raid and
  timeout notices in the history.
- [ ] Polls and predictions on a live channel, with the maintainer's go-ahead to vote and
  spend: the "Vote in polls and predictions from chat" checks, at least one poll vote
  and one small prediction.
- [ ] Cast on real hardware: Stop casting from the notification (and the lock screen on
  Android 13+), Settings and the Casting strip stops the TV, nothing plays on the phone
  and the open player closes.
- [ ] Player safety pass: live/VoD playback and resume, stream switching, minimize/restore,
  close/reopen, PiP/background audio, speed/quality and audio-only labels,
  brightness/volume/seek/pinch gestures, and floating chat with the poll and prediction
  cards over video.

### Network library without Cronet (required)

- [ ] Full on a device with Play services: choose Cronet in Debug settings, back up the
  settings, restart the app; Cronet stays selected and streams, chat and images load.
- [ ] Foss: restore that backup. Debug settings no longer show Cronet (OkHttp is selected
  or the row is hidden), and live/VoD playback, chat, images and search all load. Repeat
  with a cold start after the restore.
- [ ] Foss: About shows no "built-in update support" line.

### Chat history from Twitch (required)

- [ ] Signed in, open a live channel with active chat: recent messages appear above the
  live ones with names, colors, badges, emotes, cheers, reply headers and timestamps.
- [ ] Settings → Chat → turn off "Load recent messages from Twitch when signed in", reopen
  the stream: recent messages still load (from recent-messages.robotty.de).
- [ ] Signed out: recent messages still load (from the third-party service).
- [ ] Recent message limit at a low value (for example 5): no more than that many history
  messages appear, plus a gray quote row above each reply.
- [ ] Floating chat shows the history the same way.

### Recent chat request ownership

- [ ] On a slow connection, let live chat open and reconnect while loading history. Check simultaneous history requests for the same channel coalesce, and a later deliberate reconnect can still load history. Switch streams during a pending load and check the new chat never shows the old channel's history.
- [ ] Interrupt a history request by losing the network or backgrounding the app. Check automatic reconnect fetches the interrupted history once. Repeat after history has arrived and check it does not duplicate.

### Vote in polls and predictions from chat (required, #129)

Needs a channel running a poll or a prediction, and an account signed in with a web
token. Voting uses the tester's free poll vote and their Channel Points.

- [ ] Poll, signed in: each choice is a button. One tap votes; the card then shows each
  choice with a bar and its share, with a check on the chosen one. Tapping twice quickly
  still sends one vote.
- [ ] Poll already voted on twitch.tv: tapping a choice says "You already voted in this
  poll" and shows the results.
- [ ] If a vote isn't confirmed, the card says so and only the same choice can be tapped
  again.
- [ ] Prediction, signed in: tapping an outcome opens the sheet with the balance and 10,
  100, 1,000 and Custom (amounts above the balance are disabled). 100 is picked to start
  (10 with less than 100 points), so the button reads "Predict 100". "Predict <amount>"
  spends it and closes the sheet; the card says "You predicted <amount> points on <outcome>" and
  the other outcome can't be picked. Opening the same outcome again adds points.
- [ ] A custom amount below 10 or above the balance can't be sent. With airplane mode
  on, "Predict" says the balance couldn't be loaded and spends nothing. (A connection lost
  after sending, which only offers "Try again" with the same amount, is covered by unit
  tests.)
- [ ] The sheet closes by itself when the prediction locks. Rotate with the sheet open: the
  amount stays.
- [ ] Signed out: both cards show the results with "Sign in to vote", which opens sign-in.
  After signing in, ThystTV restarts as it does for any sign-in, so the player closes.
  If Twitch no longer accepts the sign-in, the card or the sheet says so and offers the
  same button.
- [ ] Floating chat, landscape and a tablet: the buttons and bars stay readable on video and
  never cover the close button, and tapping the X closes the card without voting; PiP still
  hides the cards, and entering PiP with the prediction sheet open closes the sheet.
- [ ] TalkBack: each result row is read once (choice, share, your choice or the winner), and
  "Voting…", a vote notice and "You predicted …" are announced.
- [ ] Results after the poll ends: the winner is marked and no buttons remain.

### Prediction retries after a balance refusal

- [ ] After Twitch fails to confirm a spend, retry the same amount. An insufficient-points or maximum-points response leaves that amount locked and only offers the same retry. A confirmed duplicate shows the spend as placed.

### 1.7.1 signed release candidate

On November 28 the maintainer tested the floating chat v2 debug build on a physical
phone and confirmed free placement, drag feel and options, leading to the final grip
change (`9072ca18f`, bundled in `debug-patch171-9f9e5cb58`). Debug builds do not
certify the signed release APK. Record exact candidate SHA, run ID, APK hash, device
and results in the release PR/RC evidence; adding evidence must not change the frozen
source tree.

- [ ] Upgrade official 1.7.0 with the exact signed 1.7.1/code20 APK; preserve accounts,
  settings, Stats, bookmarks, downloads and saved floating chat positions. Signed-in
  offline cold start: Saved/Bookmarks/Downloads remain usable; restore networking and
  retry.
- [ ] Floating chat card: drag flush to every edge/corner from the top drag bar (taps
  reach chat underneath; side-edge drags move the card instead of going back), corner
  resize grip shows only with player controls and finishes an active resize if controls
  hide, **Aa** switches Clear/Shade/Solid, text sizes, Bold, Fade old messages and Reply
  bar without reconnecting chat, Quality/Speed/More draw in front of the card (**Aa**
  opens beside it on the video side), gesture sliders fade the card, and PiP / Hide chat
  hide and restore it cleanly.
- [ ] Player safety pass: live/VoD playback and resume, stream switching, minimize/restore,
  close/reopen, PiP/background audio, speed/quality and audio-only labels, brightness/volume/
  seek/pinch gestures, Watch from beginning (0:00), VoD rebuffer keeping hidden controls
  down, and Display mode Cancel.
- [ ] Lists, chat and reliability: Following → Live quiet 2-minute auto-refresh and
  offline hold (#128), poll/prediction/room-status card tap shield (#129), Helix
  `/timeout` durations, clip chat download when VoD is deleted (#117), settings backup
  restore surviving subsequent settings edits (#120) and German UI layout check.
- [ ] Updater discovery, install permission and installer handover.

### 1.7.1 fixes

Required for the integration debug build of the 1.7.1 fix branches. None of these has been
checked on a device yet.

- [ ] Chat `/timeout` while signed in with the Helix (API) login: `/timeout <user> 10m`,
  `/timeout <user> 300`, `/timeout <user>` (10 minutes) and `/timeout <user> 1w` time the
  user out for that long, not a ban; `/timeout <user> soon` and `/timeout <user> 3w` show
  the invalid-duration notice and change nothing. Use a channel you moderate and a test
  account; `/untimeout` afterwards.
- [ ] Clip download with **Download chat** on finishes as Downloaded; a clip whose VoD is
  gone downloads without replay chat. Turn networking off during the chat step: the
  download ends as paused (Pending) and resumes, never stuck at Downloading.
- [ ] Settings backup and restore: back up, change several settings, restore only the
  settings `.xml`, then change any setting and reopen Settings; the restored values stay.
  Restore settings and database together in either pick order: both are restored and
  the app restarts once. Picking another `.xml` file (not a settings backup) changes nothing.
- [ ] Landscape VoD: start a pinch while the controls show; they fade out and the Fit/Fill
  slider reads clearly. Three-finger pinch: lift one of the first two fingers while the
  third stays down; the pinch commits and nothing else starts until all fingers lift.
- [ ] Seek in a very short freeform/desktop window (shorter than about 94 dp): the slider
  shows without a clipped caption; a normal window still shows the caption.
- [ ] German UI (Settings → Language → Deutsch): main tabs, sort/period dialog, downloads,
  player and chat strings read naturally and none are cut off at 100% and 200% font size.
- [ ] On a live stream with a recording, Rewind live stream → Watch from beginning: playback
  starts at 0:00 of the recording, not near its end. Watch last 3 minutes still starts
  about three minutes before the edge. With Settings → Player → "Save positions of watched videos" off,
  background the app during that playback, simulate process death
  (`adb shell am kill <package>`) and return to it: it resumes at the start, not the edge.
- [ ] On a live stream with no recording and the local rewind buffer on (and enough free
  storage), Watch from beginning starts at the oldest saved moment, not near live.
- [ ] Player ⋮ → Display mode: the dialog's button reads Cancel and closes it unchanged.
- [ ] VoD with the controls hidden: throttle or drop the network until it rebuffers and
  resumes; the controls stay hidden (the floating chat card stays put). Pause, the end of
  the VoD and a playback error still bring the controls up. A tap during a stall still
  shows them and they hide again after 3 s.
- [ ] Following > Live (#128): leave it open while a followed stream ends; within about two
  minutes its card leaves the list without a pull to refresh and without a spinner. Scroll
  down, wait: the list doesn't jump to the top. Switch to another app or tab for a few
  minutes and come back: the list reloads at once. Pull to refresh still shows the spinner.
  In airplane mode the list keeps its streams and doesn't retry in a loop; turn it off and
  the list reloads by itself. With no followed streams live, "Nothing here" stays put
  through a reload (no spinner flash).
- [ ] Chat poll and prediction cards (#129): tapping the card's text or options opens no
  message menu and selects nothing behind it; the card's close button still works. The same
  for the room status banner shown for a few seconds on joining (slow mode, followers-only).
  With TalkBack on, the cards don't announce "double tap to activate".
- [ ] Regression pass: live/VoD playback, stream switching, minimize/restore, close/reopen,
  PiP/background, speed/quality, gestures and floating chat.

### 1.7.0 signed release candidate

On November 21 the maintainer tested the combined debug build (`debug-cutoutedge-a90fc3dc9`)
on a physical phone and confirmed gestures (both styles and camera-cutout volume with Draw
behind cutouts on), live/VoD playback and the post-1.6 fixes working. Debug builds do not
certify the signed release APK. Record exact candidate SHA, run ID, APK hash, device and
results in the release PR/RC evidence; adding evidence must not change the frozen source tree.

- [ ] Upgrade official 1.6.0 with the exact signed 1.7.0/code19 APK; preserve accounts,
  settings (including Spoiler Shield, Spoiler-free VODs, local rewind buffer and Gesture
  indicator defaults), Stats, bookmarks and downloads. Signed-in offline cold start:
  Saved/Bookmarks/Downloads remain usable; restore networking and retry.
- [ ] Live/VoD/download playback and resume, stream switching, minimize/restore,
  close/reopen, PiP/background, speed/quality and audio-only labels, floating chat.
- [ ] Gesture feedback in both **Sliders** and **Number in the center** styles: smooth 1%
  brightness/volume, camera-cutout vertical volume/brightness with Draw behind cutouts on
  and off, side-chat open edge placement, accelerating VoD seek with length caption (and
  target-only on spoiler-free VoDs), horizontal-lock chat swipe guard, and System Back/bars.
- [ ] Portrait live controls stay in one bottom row with centered play/pause and overflow.
- [ ] Weak-signal chat reconnection, live-download chat socket stop, `clips.twitch.tv` and
  `/embed?clip=` deep links, and clip download durations/fresh-clip replay chat.
- [ ] Sign-in return via the ThystTV app icon after switching to an authenticator/SMS app
  (and verify existing 1.6.0 launcher icon still opens ThystTV after upgrade).
- [ ] Settings: Spoilers screen, Player > Live section, category-aware search and wide
  two-pane selection; Stop casting from Settings on real Cast hardware when available.
- [ ] Updater discovery, install permission and installer handover.

### 1.6.0 signed release candidate

On November 13 the maintainer reported the combined #87–#94 debug build working.
The #96–#98 changes were checked on an emulator and supplied as a combined debug
build. Neither certifies the signed APK. Record exact candidate SHA, run ID, APK
hash, device and results in the release PR/RC evidence; adding evidence must not
change the frozen source tree.

- [ ] Upgrade official 1.5.2 with the exact signed 1.6.0/code18 APK; preserve
  accounts, settings, Stats, bookmarks and downloads. Signed-in offline cold
  start: Saved/Bookmarks/Downloads remain usable; restore networking and retry.
- [ ] Live/VoD/download playback and resume, stream switching, minimize/restore,
  close/reopen, PiP/background, speed/quality and audio-only labels, gestures and
  floating chat.
- [ ] Spoiler Shield on streams, VoDs, clips, the player title, notifications,
  bookmarks and downloads; remove and timed entries expire.
- [ ] Live rewind: Watch last 3 minutes; with the local rewind buffer on, rewind
  a stream without a recording and leave it to confirm the buffer is deleted.
- [ ] Create clip as a signed-in viewer, including the one-time permission grant
  for an older sign-in; Watch clip, Copy link, Share and Edit on Twitch.
- [ ] Two-pane Settings on a tablet, foldable or landscape phone, and the download
  progress card while downloading, offline and finished (sections below).
- [ ] Chat keepalives, countdowns and cards (section below).
- [ ] Updater discovery, install permission and installer handover. When a
  receiver/TV is available, repeat the existing Cast/TV matrices; document gaps.

### Chat keepalives, countdowns and cards

Required for the deadline-based chat keepalive and chat card change
(`.agent/plans/active/2026-11-07-implicit-state-machines.md`).

- [ ] Signed out, keep a quiet live channel's chat open for 15+ minutes (the IRC
  ping runs after one quiet minute). Messages keep arriving without reconnect
  notices. Signed in, send a message after 15 idle minutes.
- [ ] Airplane mode for 30 s and back: chat reconnects once. A manual disconnect
  stays disconnected.
- [ ] Weak signal without a network loss: keep the player open where the signal
  drops out for a minute or more while Android still shows the network (a lift,
  a basement, or on an emulator `adb root` then
  `adb shell iptables -I OUTPUT -p tcp -d <irc-ws.chat.twitch.tv address> -j REJECT --reject-with tcp-reset`
  for 2 minutes, then `-D` the same rule). Chat shows at most one disconnect line,
  then joins again within about 30 s of the signal returning, without leaving the
  player. Repeat with `-j DROP`: a silent dead connection is replaced within about
  70 s. Channel points, polls and 7TV updates come back too.
- [ ] Live download with Download chat on (emulator, `adb root`): let a stream
  download finish, or cancel it. Within about 10 s `adb shell netstat -tn` lists no
  connection to the address of `irc-ws.chat.twitch.tv` (look it up with `nslookup`),
  and none comes back a minute later. With the end wait on, the next stream's
  download still saves its own chat.
- [ ] Signed in with a revoked token (disconnect ThystTV at
  twitch.tv/settings/connections without signing out in the app), open a live
  channel on an emulator with `adb root`. Chat reading keeps working. Polling
  `adb shell netstat -tn` shows the rejected chat sign-in reconnecting at growing
  intervals up to about 30 s, not every second. The weak-signal and airplane-mode
  checks above still rejoin quickly once a connection has held for 10 s.
- [ ] Signed in for 15+ minutes: channel points accrue and the claim appears.
- [ ] Poll and prediction cards count down. On a channel that is not playing, turn
  the screen off for 30 s and back on: the countdown shows the real time left.
- [ ] Debug > EventSub chat on a busy channel: messages flow and continue after a
  quiet minute. Floating chat and PiP/background chat behave as before.
- [ ] Poll: close the card while voting is open; it stays closed, then the result
  appears with the winner marked and hides 20 s later. Prediction: closed while
  open, it reappears when locked; a locked card that was closed does not reappear
  for the final outcome.
- [ ] Raid: the card shows the target and viewer count; tapping it opens the
  target, the close button hides it, and with auto-switch on the player follows
  the raid when it goes through. A cancelled raid hides the card.
- [ ] With a poll or prediction card showing, switch dark mode: the card stays,
  and its countdown shows the real time left.
- [ ] As a moderator, change chat modes twice within five seconds: the banner
  stays up for five seconds after the second change.

### 1.5.2 signed release candidate

On October 31 the maintainer accepted the supplied lifecycle/mini-player debug
builds (#80/#82). The reports did not identify every scenario/device, and those
APKs excluded the gesture stack. They do not certify the combined signed APK.
Record exact candidate SHA, run ID, APK hash, device and results in the release
PR/RC evidence; adding evidence must not change the frozen source tree.

- [ ] Upgrade official 1.5.1 with the exact signed 1.5.2/code17 APK; preserve
  accounts, settings, Stats, bookmarks and downloads. Signed-in offline cold
  start: Saved/Bookmarks/Downloads remain usable; restore networking and retry.
- [ ] Live/VoD/download playback and resume, explicit VoD timestamps, stream
  switching without old audio, close/reopen, speed/quality and audio-only labels.
- [ ] The issue #71 startup/restore/offline/PiP Audio only matrix below, plus
  minimize/restore and background/lock behavior with both audio settings.
- [ ] Chat swipe: live anywhere; VoD edge strip preserves seek/speed, hides
  floating chat and respects system Back. Repeat with the setting off and RTL.
- [ ] Enable Extended zoom: pinch beyond Fill, drag, pinch back to recenter;
  adding/lifting a second finger does not jump. Minimize, portrait and PiP,
  including PiP mid-pinch, clear magnification. Default-off behavior stays normal.
- [ ] Mini-player on phone/foldable and tablet, orientation/resizing/folding,
  maximize and PiP entry/return; no device-shaped bands, clipping or stale scale.
  Repeat in RTL on an extra-wide landscape window: minimize, reinitialize and
  drag/release with both corner snap and free movement; check every boundary,
  cutout/navigation/keyboard insets and restore the original layout direction.
- [ ] Floating chat drag/resize/readability; gesture-guide rows reachable on a
  landscape phone and at enlarged text. Full-player controls remain usable.
- [ ] Updater discovery, install permission and installer handover. When a
  receiver/TV is available, repeat the existing Cast/TV matrices; document gaps.

Known residuals are listed in the release notes and task ExecPlans: rare
three-finger pinch ownership, failed-load reopen and startup timestamp fallback.

### Player lifecycle races (issue #71)

Required on a physical phone with the default Media3 backend:

- [ ] Process death: background a VoD, kill the app (`adb shell am kill`), reopen
  and change dark mode or font size within 2 s. One load, resumed at the saved
  position, controls responsive.
- [ ] Don't keep activities, background audio off: leave and return online and
  offline. The first exit pauses (or switches to audio only with background
  audio on), also offline; after reconnecting, returning resumes normally.
- [ ] Leave a VoD and a live stream while they are still loading and return
  after they would have loaded: playback starts, never a black player.
- [ ] Background a VoD, stop the player service (`adb shell am stopservice
  <package>/com.github.andreyasadchy.xtra.ui.player.PlaybackService`), return,
  then press Home and return again at once while it reloads: one reload,
  playback resumes.
- [ ] PiP Audio only right after opening a VoD or live stream (before video
  shows): one tap switches to audio only in the background once playback
  starts. Expanding PiP before then stays in the app. A second tap leaves PiP.
- [ ] Ordinary VoD resume, a VoD link with a timestamp, live/VoD minimize/restore,
  close/reopen, stream switching, speed/quality, gestures and floating chat.
- [ ] Upgrade over the released 1.5.1 with a player open.

### Mini-player aspect ratio

- [ ] Live and 16:9 VoD on a near-square foldable, landscape tablet and landscape
  phone: minimize. The visible mini-player is 16:9, with no window-shaped empty
  bands around the picture, no stretching and no clipped bottom on wide phones.
- [ ] While minimized, rotate, resize a split-screen window, fold/unfold and
  repeat maximize/minimize. It stays above the bottom navigation; full-player
  sidebar/floating chat and half-fold layouts restore correctly.
- [ ] Try a non-16:9 video: Fit can keep legitimate source letterboxing. Change
  quality, switch live/VoD, close/reopen, enter/leave PiP from maximized and
  minimized states, and background/restore. Video stays visible with one source.
- [ ] Speed/quality, brightness/volume/seek gestures and floating chat still work
  after restoring. Retest on the reporting physical device and tablet.

### Mini-player list clearance

- [ ] Minimize a live stream above Following, Search and Saved. Scroll to the last row and activate it. Restore or close the mini-player and check the bottom space clears.
- [ ] On a foldable or tablet, rows stay visible beside the mini-player while scrolling. On a channel page, swipe between Videos and Chat: the newest chat message stays above the mini-player.
- [ ] Move a freely positioned mini-player to the other bottom corner and then toward the top. Check RTL, rotation, foldable/tablet, TV focus and navigation tabs hidden.
- [ ] With free positioning off, fling the mini-player down to close it. A tap restores and horizontal dismissal still works. Slow or upward drags past touch slop, canceled downward gestures and a second finger joining a downward swipe leave the mini-player in place. With free positioning on, a downward drag still moves the player.
- [ ] Try scrolling the feed near the mini-player edge. Check that flings starting on the list scroll the feed and that touch near the edge does not dismiss playback accidentally.
- [ ] Check live and VoD playback, switching, minimize/restore, close/reopen, PiP/background, speed/quality, gestures and floating chat.

### 1.5.1 release candidate

On October 27 the maintainer reported that upgrade, offline cold start and player
smoke tests pass on a pre-release build (not this signed candidate), and live
casting works on a Chromecast with Google TV. No Cast receiver is available for
this candidate. "Stop casting and play here" is covered by unit tests and two code
reviews only.

Required on the exact signed 1.5.1 candidate:

- [ ] Upgrade official 1.5.0 and preserve accounts, settings, Stats, bookmarks and
  downloads. Cold-start while signed in and offline, then restore networking and
  retry.
- [ ] Resume a partly watched VoD and a download: both start at the saved
  position. Open a VoD link with a timestamp. Change live quality: playback
  continues at the live edge.
- [ ] Live/VoD playback, stream switching without old audio, minimize/restore,
  close/reopen, PiP/background, speed/quality, gestures and floating chat.
- [ ] Updater discovery, download, install permission and installer handover.
- [ ] When a receiver is available: the Optional Google Cast checks below.
- [ ] Delay the initial live playlist, connect Cast and immediately close or clear
  playback. Complete the lookup: old receiver media must not start. While lookup
  is pending, an alternate backend must be refused until the service releases
  the source. Repeat receiver failure immediately followed by a newer live/clip
  start: the old fallback must not disconnect the newer source.
- [ ] Retain receiver playback after app exit, reopen and open a VoD. Close or
  replace its screen before URL resolution, while the source command is pending,
  and after rejection: unrelated receiver media must continue. Also close a
  successfully accepted source before its result reaches the UI: that source
  must stop, without affecting a later replacement.
- [ ] Pause receiver media, then start a different live stream with a delayed
  playlist: the previous item stays paused until the replacement starts. Repeat
  background/return and screen recreation before source acceptance arrives;
  the returning screen must regain controls and close only its own source.

### 1.5.0 release candidate

On October 23 the maintainer reported that mobile testing of the earlier 1.5
debug candidate works. This is general phone smoke evidence; the report did not
identify a device, certify every scenario below, or test the final signed APK.
Cast and physical TV hardware are unavailable. Cast is labelled experimental and
both Cast and Keep casting after closing the app remain off by default.

Required on the exact signed 1.5.0 candidate:

- [ ] Upgrade official 1.4.0 and preserve accounts, settings, Stats, bookmarks and
  downloads. Cold-start while signed in and offline: open Saved, Bookmarks and
  Downloads, then restore networking and retry.
- [ ] Live/VoD playback, stream switching without old audio, minimize/restore,
  close/reopen, PiP/background, speed/quality, gestures and floating chat.
- [ ] Brief network loss and recovery; background VoD/clip recovery gives up
  after its finite budget. Pause, source changes and foreground return cancel
  stale retries.
- [ ] Updater discovery, download, install permission and installer handover.
- [ ] Real Cast receiver: local/remote handoff, live/VoD, disconnect, app exit
  with keep-casting off/on, notification control and reopening/switching streams.
- [ ] Keep casting, remove the task, reopen with no player screen: a download
  explains the rejection and leaves receiver media unchanged. Switch to each
  alternate player backend and try live/VoD/clip/download; it must not create a
  second owner. Repeat after receiver disconnection returns playback locally.
- [ ] While casting valid online media, start a phone-local proxy URL (localhost,
  IPv4/IPv6 loopback or wildcard): reject it and preserve the old receiver media.
  Rapidly replace/close the pending screen; a late rejection must not close the
  new player. Repeat background/restore and rotation during command completion.
- [ ] Authenticated TV phone/QR sign-in, browser fallback and physical D-pad/codec
  behavior. The emulator and state tests do not certify hardware compatibility.

### Opus review corrections (required)

The [correction handoff](OPUS_REVIEW_FIXES.md) records automated checks and the
API 36.1 emulator's short/long outage and wide PiP observations. These do not mark
the physical-device checklist below completed.

- [ ] With a service already running, change Cast off/on, close/reopen playback,
  connect/disconnect and switch live/VoD sources. Confirm one playing owner,
  capability-based route UI and receiver volume/speed retained across switches.
- [ ] Return locally while buffering with keep-screen-on-when-paused enabled.
  Check video-only PiP shape from wide/sidebar/fold layouts, then portrait chat
  PiP from a scrolled-up chat and return to normal message following.
- [ ] Open/close the player repeatedly and check retained fragments with a heap
  dump; static observer tests do not measure retained heap on actual hardware.

### Stream proxy disclosure

- [ ] In both builds, open Settings → Proxy with a fresh profile. Use custom proxy starts off, and the summary names the TTV.lol preset, the IP address and the channel login before enabling it.
- [ ] With Material 3 on and off, open the URL editor and check the playlist requirement appears above the editable value. Change the URL and confirm it is preserved. A blank URL plays directly from Twitch.
- [ ] On a phone and TV, check the full summary is readable at enlarged font sizes while the switch is off.

### HTTP media-playlist proxy during ads

- [ ] With an explicitly configured controlled HTTP proxy, disable the separate custom playlist URL switch. Check direct media-playlist requests before an ad, proxy requests across several refreshes during a detected ad and direct requests when it ends. Try Auto and a selected quality, change quality during the break and check a second ad after switching channels.
- [ ] Repeat with an unavailable proxy, across stream switches and when entering PiP/background during an ad. Wait for any old probe to end and confirm it does not change the new stream's routing. Check direct playback without a configured connection proxy.
- [ ] Use a proxy that returns an HTTP error and check playback retries directly once. Pause before recovery and check playback stays paused. Use a passthrough proxy with Hide during ads enabled and check the app suppresses the ad and restores audio/video when the break ends.
- [ ] Check both builds and the default and legacy ExoPlayer backends, plus live/VoD, switching, minimize/restore, close/reopen, controls, gestures and floating chat.

### TV device-code sign-in (required)

- [ ] Use a disposable account: entering the existing login activity revokes its
  previous login tokens. On TV, reach phone sign-in by D-pad, read the limitation,
  cancel and continue. Browser sign-in must remain available.
- [ ] Scan the QR on a real phone and compare the displayed activation code.
  Authorize, choose Check sign-in, and verify account identity and features.
- [ ] Check before approval/twice rapidly, deny/revoke the code, interrupt
  networking, expire it while visible/hidden and request a new code. Old results
  must not sign in a new session. Close/reopen and rotate during each request.
- [ ] Test browser fallback, no installed browser, phone external-code flow,
  Helix/GQL preferences, enlarged fonts, compact/wide layouts and OEM remote
  focus. All text/actions must remain readable/reachable by scrolling.

### Bounded local live recovery (required)

- [ ] Interrupt/restore connectivity during live playback in foreground, PiP,
  background and audio-only. Verify quality, speed, volume and last-frame retention.
- [ ] Stay offline over 60s and simulate repeated transient errors/buffering.
  Recovery must stop and allow manual retry. One observed validated return can
  start a finite second episode; repeated flaps must not keep rearming it.
  Healthy playback over 30s should permit another bounded recovery sequence.
- [ ] Pause during the wait, then restore the network: no automatic playback.
  Repeat close/reopen, switching, live/VoD transitions and sleep-timer expiry.
  No old player may reopen or produce double audio.
- [ ] Confirm live chat reconnects with new messages after short/long outages,
  including signed-in read/write, notices and third-party emotes. Repeat rapid
  loss/return, PiP/background and manual chat disconnect; old cleanup must not
  close the new connection, and manual disconnect must stay disconnected.
- [ ] Test ended/404, unauthorized and custom-proxy failures, including the
  one-way fallback. Transfer to a Cast receiver during a pending wait.
- [ ] Repeat live/VoD, minimize/restore, PiP/background, speed/quality, gestures
  and floating chat. Check the optional legacy backend separately.

### Website presentation

- [ ] On a physical phone and laptop, accept the visual layout in both themes;
  verify readable text and no horizontal overflow, including enlarged text.
- [ ] Select Floating chat, Player controls, Local stats, and Room to watch.
  Open the full-size control previews; confirm original images stay readable.
- [ ] Use keyboard arrows/Home/End and check focus. Open/close the demo by its
  close button, Escape, and the backdrop; focus returns to its trigger.
- [ ] Play the demo with native video controls. Closing it or hiding the page
  pauses playback. Confirm touch and audible playback on a real browser/device.
- [ ] Pause decorative motion, reload, and check persistence. System reduced
  motion stops animation; theme choice persists. Check JavaScript/storage denied.
- [ ] Follow GitHub Releases and the APK verification guide. Check downloads on
  the actual device; website browser QA is not Android installation evidence.

These checks are separate from player/device QA. Website sample-data previews
and pre-1.3 footage are labeled and do not certify current app behavior.

### October 11 1.4.0 candidate

October 12 finalization: the maintainer tested the combined debug build containing
#45–#48 and reported that everything works. Supplied screenshots show the update
prompt, install-permission and preparation dialogs, and Changelog with rounded
surfaces. This is general debug/device smoke evidence, not verification of the
official signed upgrade. The updater screenshots use a temporary external test
feed; restore the ThystTV source for the exact signed candidate's final checks.

Required on the exact signed final candidate: official 1.3.1 upgrade and preserved
accounts/settings/Stats/bookmarks/downloads; logged-in cold-start offline Saved,
Bookmarks and Downloads plus network-restoration retry; live/VoD playback, stream
switching, minimize/restore, close/reopen, PiP/background, speed/quality, gestures
and floating chat; Settings forward/back/search and all corner choices; updater
discovery, download, install permission and installer handover. Record a fresh
leak regression check separately; release APKs do not include LeakCanary.

On October 11 the maintainer installed the device-test debug build
(`com.tzii.thysttv.debug`, `1.3.1-DEBUG`, code 13, local merge `368426903` of
#30-#38) over the previous debug build on a Honor Magic V5 (Android 16). They
went through the supplied checklist (pinch pill and Fill outline, full-screen
rewind button and 1x catch-up, spoiler-free VoDs, free zoom across rotate, fold
and PiP, settings drag, gesture guide in PiP, quality, notifications, rewards)
and reported that everything seemed fine. No per-item breakdown was supplied.
LeakCanary caught a closed-player leak during that session; its fix (#39) was not
in that build. The exact signed 1.4.0 upgrade and release matrix remain pending.

### September 25 large-screen and upstream update

On September 27 the maintainer reported that the delivered debug build seemed
fine. No device/backend/scenario breakdown was supplied, so the detailed rows
below remain a regression reference rather than a claim that every case passed.

On September 30 the maintainer also reported that the latest debug APK with TV
support seemed fine and proposed preparing 1.3.1. The supplied artifact identifies
as `com.tzii.thysttv.debug`, version `1.3.0-DEBUG`, code 12. No additional device or
scenario breakdown was provided. Record this as general debug smoke evidence;
the exact signed 1.3.1 upgrade and release matrix remain pending.

- [ ] On tablet and landscape phone, brightness/volume side feedback is easy to
  see over bright/dark video, with larger icons and a thicker level track. Check
  both ends of each level; its pill must stay within the video and system insets.
- [ ] Resize to short split-screen and narrow side-chat video; return to full
  screen. Compact feedback, seek/speed/pinch indicators and chat touches remain
  correct. Repeat with large fonts and RTL.

### Expressive gesture feedback

Run the gesture checks once with Settings > Player > Gestures > Gesture
indicator on Sliders (the default) and once on Number in the center.

- [ ] Landscape phone, side chat open: swipe the left and right halves vertically.
  Sliders: brightness shows a vertical slider on the left and volume on the
  right, with no number. Number: both show their icon over the percentage in
  the middle of the video. Close the chat and repeat.
- [ ] Phone with a camera cutout, in both landscape rotations, side chat closed:
  the brightness and volume sliders sit the same distance from their screen
  edges. Repeat with Settings > UI > draw behind cutouts on; neither slider
  covers the camera.
- [ ] Vertical slider over bright and dark video at 0, mid and 100: the icon
  rides in the fill and moves above the handle when the fill is short; the dot
  at the top disappears at 100. The volume icon changes at 0 and halfway, the
  brightness icon at Auto, low, half and high.
- [ ] Brightness and volume, both styles: the slider handle stays under a slow
  and a fast drag with no stutter or delay at the start, and the number
  changes by 1. Volume changes audibly at the device's own steps, and the next
  swipe starts where the last one stopped. Only 0% mutes.
- [ ] Small split-screen or freeform landscape window: brightness and volume still
  show the vertical sliders, shorter but not clipped.
- [ ] VoD seek swipe in the lower half, Sliders: a slider at the top of the video
  shows the seek icon and the signed change (`+1:25`), the dot where you started
  and the handle where the seek lands in the VoD. Drag back past the start and
  the handle crosses the dot. Return to the start: undo icon and "Cancel", and
  the same frame as before. Push past the start or end of the video: the value
  and the handle stop. Near the end of the track the value moves beside the
  handle and stays readable. A small caption under the slider shows the target
  time and the VoD's length (`24:00 / 3:12:45`), stays centered while the handle
  moves, and still shows the position at "Cancel". Speed and pinch have no
  caption, and their slider sits exactly where the seek track does.
- [ ] Same seek, Number: the change is large in the middle with the target time
  and the VoD's length small under it (`24:00 / 3:12:45`); back at the start it
  shows the undo icon over "Cancel".
- [ ] Seek distance on a multi-hour VoD: a short, careful drag moves a few
  seconds; a medium drag a minute or two; a swipe across a landscape phone
  about an hour. On a one-minute clip, a full-width drag reaches the end and no
  further. Low and high gesture sensitivity scale it.
- [ ] Both styles read at a glance on a phone held at arm's length, over bright and
  dark video, and the value never clips (try a seek of over an hour on a long
  VoD). In a short split-screen window or the portrait player both are smaller
  and still placed right.
- [ ] Accidental seeks: tap the video with a small slide, swipe diagonally, and
  start a vertical swipe with a sideways wobble. None of them seek; the last one
  changes brightness or volume. A clear sideways swipe still seeks right away.
- [ ] Spoiler-free VoDs on: the seek slider's track starts in the middle and
  follows the finger; its caption and the number's small line show the target
  time only. Nothing in either style shows the video's length.
- [ ] Speed swipe in the upper half: the same top slider shows the speed icon and
  `1.50x`, with 1x in the middle of the track and the dot at the starting
  speed. Returning to the start restores it. Number: only `1.50x`.
- [ ] Pinch on a landscape video: the top slider shows `Fill` or `Fit` with the
  handle moving away from the middle toward the armed mode. With free zoom it
  shows the zoom percent (`125%`), with the dot where the pinch began. The
  slider does not change size between Fit, a zoom and Fill. Number: only the
  value. The first-time pinch hint still shows as the top pill.
- [ ] Gesture haptics on: one tick when a swipe starts; step ticks through volume
  steps, every 10% brightness, quarter speeds and seek intervals, evenly spaced
  under the finger as a long seek speeds up, without buzzing on a fast drag; a
  distinct detent back at a scrub's start and when a pinch arms Fit or Fill; a
  limit at auto or full brightness, mute or maximum volume, 0.25x or 4x and the
  start or end of the video. With haptics off, nothing vibrates.
- [ ] Each indicator springs in once per gesture, does not replay while dragging,
  and fades after release. With animations off, it appears without motion.
  Changing the style while the player is open applies to the next gesture.
- [ ] Light, dark, AMOLED and blue app themes, plus dynamic color: the feedback
  stays dark over video and the accent follows the theme.
- [ ] RTL language: brightness stays on the left half and volume on the right;
  the top slider still fills left to right.
- [ ] Live/VoD playback, stream switching without old audio, minimize/restore,
  close/reopen, PiP/background, speed/quality, all gestures, floating-chat
  open/drag/resize, and Stats load/rotate/range smoke.
- [ ] Refresh individual and multiple saved bookmarks, reopen Saved/relaunch and
  confirm updated title/duration/art persists without duplicate entries.
- [ ] Resume a VoD while its broadcast is still live, with a saved position past
  the listed duration. It must retain position. Repeat via cached bookmarks;
  completed VoDs with final metadata still restart, explicit timestamps win and
  downloaded segments retain their own duration behavior.
- [ ] Issue #61: reopen a partly watched VoD from Followed/channel VoDs, Saved
  and a download. Each resumes at its saved position, not 0:00. Mid-VoD,
  change quality and toggle audio-only/background audio: position is kept.
  Repeat with Cast enabled in settings but not connected.
- [ ] With no API tokens but a retained account ID, player/channel buttons reflect
  local follows. Repeat signed in through GQL and Helix fallback.
- [ ] Open chat profiles using moderator permissions and Helix fallback; follow
  dates belong to the selected viewer. Ordinary accounts without follower permission
  still show profiles. Check profiles in floating chat and ordinary followed lists.
- [ ] `/color` displays the current color through HttpEngine and legacy Cronet
  where supported; existing OkHttp/Cronet behavior remains intact.
- [ ] German/Japanese/Spanish/Russian UI: inspect changed settings, quoted labels,
  plural/count values, formatted percentages and Russian ThystTV login text.

### September 27 Android TV remote navigation

The maintainer has no TV available. Codex checked an isolated Android TV
emulator and native Android view/key tests. Physical TV/OEM remote and codec
behavior remain unverified; emulator results are recorded separately in
`TESTING.md`.

- [ ] Remote-only launch: visible focus, left/right across enabled bottom items,
  CENTER selects; UP enters content and Back at a root page returns to navigation.
- [ ] Popular, Following, Games, Saved and Stats; tabs, long feeds, empty pages,
  search, settings and dialogs; nested Back returns normally and repeated Back exits.
- [ ] Following/Saved tabs, Stats ranges and channel Videos/Chat/Clips tabs remain
  fully visible while focused, after selection and after scrolling the page.
- [ ] Channel entry shows visible focus; profile details collapse while toolbar
  and tabs remain available and leave room for video cards.
- [ ] Live/VoD controls: reveal with D-pad, play/pause, seek, quality, speed,
  volume, More, popup Back/focus restoration; keyboard slider changes persist.
- [ ] Phone and TV: enable Quality in More and hide the quick quality gear. Open
  More during startup on a slow connection and select Quality. If qualities are
  not ready, the menu and focus stay put with an unavailable message. Once
  options arrive, select Quality without reopening More. Back returns focus to
  More on TV. After a reload, stale quality labels must disappear. During Cast,
  selecting Quality still explains that the receiver manages it.
- [ ] Stream volume (#164), phone and TV: start muted, confirm the crossed speaker
  before opening the slider, then move through 1/29/49/50/100% with touch or D-pad.
  Check low/full speaker at 49/50%, mute and restore 29%, hold a drag over 1.5 s,
  then release and verify dismissal and focus. TalkBack should report the current
  state on the trigger and the next action on the toggle. Device volume must not
  change this icon. Recheck after switching live streams, opening a VoD, changing
  quality/speed, minimizing/restoring, PiP/background, and closing/reopening;
  verify gestures and floating chat. Repeat with the quick control hidden via More.
- [ ] Minimize, focus/restore mini-player, close/reopen, stream switching,
  PiP/background and chat controls. No focus reaches covered browse content.
- [ ] Phone/tablet gestures and floating-chat interaction remain regression areas.

### Following channel pins

- [ ] In Following → Channels, pin two channels, including one on a later page. They move to the top in pin order. Keep scrolling to check there are no duplicates and the rest of the list respects the selected sort.
- [ ] Restart the app and check the pins still open the right channels. Test signed-out and signed-in separately, and check a different account starts with its own pins. An explicitly pinned channel remains a local shortcut until unpinned.
- [ ] Pull to refresh and change sort with pins present. Unpin a channel and check it returns to the ordinary sorted list when followed. On TV, use D-pad Right to focus the pin, Center to toggle and Left to return to the row. Check the mirrored path in RTL, the accessible labels and large text on a compact phone.

### Most watched by me

- [ ] In Following → Live and Following → Channels, sort by "Most watched by me". The channels watched longest in ThystTV come first and pins stay on top in Channels. Save as default, restart and check both tabs keep their own choice.
- [ ] With more than 100 followed channels, check that a favorite from the end of the list is at the top. Switch tabs, then leave the app and return: the bar names the sort of the tab on screen.

### Drops progress and claims

- [ ] Signed in, open the three-dot menu on Games, Popular, Following, Saved and Stats: Drops is there. Signed out it is not.
- [ ] Watch a live channel with Drops for a few minutes, minimize it and open Drops. The campaign shows its rewards, and the minutes go up while the page is open.
- [ ] With the game account linked, finish a reward and press Claim. It turns to Claimed, stays so after restarting the app, and twitch.tv/drops/inventory agrees. Nothing is claimed without the button.
- [ ] A campaign whose game account isn't linked says so, and Link account opens the browser. A reward earned there says it needs the link and has no Claim button; after linking, Claim appears within a minute. Twitch's own badges and emotes can be claimed without linking.
- [ ] Offline, the page says it couldn't load; back online it fills within a minute or on Refresh. Lose the connection with the list open: it stays, with a note that it couldn't update, until the next update works. Check light and dark, large text, a tablet or unfolded foldable, and D-pad movement through every reward on TV.

### Following view cleanup

- [ ] Open available Following tabs, leave and return repeatedly, then rotate or
  recreate the screen. Tabs and lists still load; first insertion keeps position
  and later prepends still scroll to the top.
- [ ] After leaving Following, inspect a fresh LeakCanary result from the rebuilt
  APK. The previous destroyed pager/RecyclerView retention groups must not recur.
  Keep heap dumps and private analysis out of public issues and commits.

### Two-pane settings on wide windows

- [ ] A window at least 840dp wide (tablet or unfolded foldable in landscape, landscape
  phone, Android TV) opens Settings with the sections list on the left and Theme on the
  right, Theme marked in the list. Narrower windows keep the single list.
- [ ] Tap each section: it replaces the right pane and becomes the marked row. Player
  buttons > Player menu keeps Player buttons marked. Tapping the open section again
  does nothing.
- [ ] Back and the toolbar arrow: from a section's sub-screen they return to the
  section; from a section they leave Settings. Hold, cancel and finish a predictive back
  swipe on both.
- [ ] Search on a wide window: a result opens its section on the right, scrolls to
  the row and marks that section in the left list at once, without touching the list;
  a result from the main list (Backup, Check for updates) closes search and scrolls the
  left list to it.
- [ ] Rotate or fold/unfold between wide and narrow while a section is open: the same
  section stays open, no blank pane, and Back still works. Open search from the narrow
  main list, then widen the window: Back closes search instead of leaving Settings,
  and the right pane shows Theme rather than a second copy of the list.
- [ ] Toggle Live notifications, Backup and Restore from the left list. The app bar lifts
  with the right pane's scrolling.
- [ ] Android TV: D-pad moves between the list and the open section and back.

### Spoilers screen and Live section

Upgrade from 1.6.0 with Spoiler Shield rules, Hide previews off, Spoiler-free VODs on
and the local rewind buffer on at 1 GB.

- [ ] Settings > Watching has a Spoilers row (eye icon) below Chat. It opens Spoiler
  Shield (Protected channels and categories, Hide titles, Hide previews) and Videos
  (Spoiler-free VODs). The upgraded values are kept and the rule count is right.
- [ ] UI settings no longer show Spoiler Shield, and Player settings no longer show
  Spoiler-free VODs. Player settings has a Live section with Local rewind buffer and
  Buffer size (greyed out while the buffer is off), above Videos.
- [ ] Changing each spoiler setting on the new screen still takes effect in lists, the
  player and downloads, and a backup made before the update restores them.
- [ ] Search "spoiler": all four spoiler settings appear, each labelled "Spoilers ·"
  with its section. Search "live": Local rewind buffer and Buffer size appear as
  "Player · Live".
- [ ] Two-pane window: the Spoilers row is marked while its screen is open, including
  when opened from search.

### Live chat delay

- [ ] In Settings → Chat → Messages, set "Delay live chat" to 5 seconds and open a live stream. Chat follows about 5 seconds later than on another device. Your own messages, polls, predictions and raids appear at once. The latest messages don't flash up when the stream opens.
- [ ] Change the delay while watching: a shorter one catches up, 0 shows what was waiting, a longer one leaves a short pause. A message a moderator deletes while it waits never appears.
- [ ] A channel's Chat tab, VoD chat and a local rewind are not delayed. Disconnect and reconnect chat, minimize and restore, go to the background and back.

### Local chat filters

- [ ] In Settings → Chat → Messages, enter a username and a word or phrase. Open a live channel and a VoD with replay chat. Matching usernames and words are hidden in incoming and loaded messages, including quoted reply headers. Polls, predictions and server notices remain available.
- [ ] Check exact usernames, whole words, case differences and commas. Clear both filters and reopen chat to restore normal display. Settings and matching behavior remain local to the app.
- [ ] A deleted message matching a filter shows a generic deletion notice. A subscription notice whose attached chat message matches keeps the announcement and hides the attached body. Check phrase matching on API 23 and locale-aware display in RTL.

### Swipe to show or hide chat

- [ ] Gesture navigation, landscape live stream, controls hidden: swipe right to
  left across the middle; side chat opens once. Swipe left to right; it closes.
  Neither swipe triggers Back or minimizes the player.
- [ ] VoD and clip: a horizontal swipe in the middle still seeks (lower half) or
  changes speed (upper half). A swipe that starts just inside the right edge
  (not in the Back zone) opens chat; with chat open, the same strip next to the
  chat closes it. Repeat with three-button navigation.
- [ ] Floating chat showing: swipe toward the chat side hides it; swipe the other
  way does nothing. On a VoD, start in the strip just inside the right edge and
  swipe right: it hides, also on a tablet. Double tap still cycles hidden, side
  and floating.
- [ ] Settings → Player settings → Gestures → Swipe to show or hide chat off, or
  chat disabled: horizontal live swipes do nothing and the gesture guide drops
  the row. With gestures off entirely, nothing changes either.
- [ ] Phone in landscape on a VoD: open Player gestures from the player menu.
  Every row, down to the swipe row, can be scrolled into view above Got it.
- [ ] Vertical swipes on the right half still change volume. A swipe with the
  controls showing still minimizes. Pinch and double tap work as before.
- [ ] Foldable inner screen, book and tabletop postures, and an RTL language
  (chat on the left, directions mirrored).

### Pinch free zoom

- [ ] Near-square foldable inner screen (or a tablet in landscape): pinch out
  partway, release, and confirm the picture stays centered at that zoom. The pill
  reads "Zoom N%" between Fit and Fill, with a haptic tick at each end when
  enabled. Open another stream or VoD: the zoom is kept.
- [ ] Landscape phone: a short pinch still reaches Fill and back to Fit; ends snap
  within about 5%. Pinching past either end resists and settles back.
- [ ] The pill keeps one width through Fit, Zoom N% and Fill, its bar moves
  smoothly, and reaching Fill flashes a white outline once. Brightness, volume,
  seek and speed pills keep their usual font and size.
- [ ] While zoomed, rotate, fold/unfold, open/close side chat, resize split screen,
  minimize/restore, enter/leave PiP and close/reopen. Portrait, the mini-player and
  PiP show plain Fit; full-screen landscape returns to the zoom, never past Fill.
- [ ] More → Display mode shows the zoom as the current choice; choosing Fit, Fill
  or Stretch clears it. Stretch and Android 6 keep the Fit/Fill toggle.
- [ ] Live, VoD and clips on all three backends; a double tap followed by a pinch
  still restores chat.

### Extended zoom

Turn on Player settings → Gestures → Extended zoom.

- [ ] Landscape phone and foldable inner screen: pinch out to Fill, keep pushing
  through the resistance and confirm magnifying continues smoothly from the
  resisted size, without a jump. The pill reads "Zoom N%". Magnifying stops at
  about 4× Fit with a short resistance.
- [ ] Magnify on a corner detail (a minimap or scoreboard): it stays under your
  fingers, and the picture never shows black past its edges. Content that Fill
  crops can be brought into view.
- [ ] Release just past Fill: it settles back to Fill. Release further out: the
  magnification and position stay. Pinch in again: it resumes from there, and
  reaching Fill gives a tick and the white outline and settles centered.
- [ ] While magnified: open/close side chat, fold/unfold and change stream quality.
  The same detail stays centered. Minimize, rotate to portrait, enter PiP or
  choose a mode in More → Display mode: playback returns to plain, centered Fill.
- [ ] While magnified, with the controls hidden, drag with one finger on live and
  on a VOD: the picture follows the finger in every direction and stops at the
  video's edges. Brightness, volume, seek, speed and the chat swipe do not
  trigger, and there is no pill or haptic. Taps still show the controls.
- [ ] Mid-drag, put a second finger down and pinch: zooming continues from the
  dragged position without a jump. Put a second finger down and lift it
  without pinching: the drag continues without a jump.
- [ ] More → Display mode lists the magnification as "Zoom N%". Double tap still
  toggles chat. At plain Fill, brightness, volume, seek, speed and the chat
  swipe work as before. The gesture guide lists "Drag while magnified" only
  with the setting on.
- [ ] With the setting off, pinching past Fill only resists and settles back,
  as before. A 16:10 tablet with the setting on: Fit and Fill still snap, and
  magnifying past Fill works.

### Reverse portrait

- [ ] By default, turning the phone upside down does not turn the app over; other rotation behaves as in 1.8.2.
- [ ] Turn on Settings → UI → Allow upside-down portrait: Settings follows at once and the main screen on return. Turn it off again and check both go back.
- [ ] With the option and auto-rotate enabled on a phone that supports reverse portrait, turn it 180 degrees on Following, Settings, sign-in and the player. Check views, touch coordinates and window insets.
- [ ] With rotation locked, check normal portrait remains fixed. Enter fullscreen and minimize, restore immediately, and open another stream during the minimize animation. Verify nothing overrides the visible player's orientation.
- [ ] Enter PiP within 500 ms of landscape minimize, then expand. Repeat after the 500 ms window and check the returned player and browse layout with auto-rotate on and off.
- [ ] Check live and VoD, stream switching, minimize/restore, close/reopen, PiP/background, speed/quality, gestures, floating chat, and Android TV landscape.

### Half-folded layout

- [ ] Foldable inner screen, landscape, side chat open: half-fold like a laptop.
  Video fills the top half above the hinge, chat the bottom half; unfolding
  returns to the side chat without a flash of the wrong size.
- [ ] Tabletop with floating chat: chat docks below the hinge and floats again
  in its old place after unfolding. If the chat button is used while docked
  (it cycles hidden and docked only), unfolding keeps the sidebar.
- [ ] Tabletop with chat hidden: video stays above the hinge. Portrait tabletop
  behaves the same instead of the 16:9 stack.
- [ ] Tabletop keyboard: tap the chat input; the input and a few chat lines stay
  above the keyboard; switch to its emoji panel or change keyboard height and
  confirm the input stays reachable. Closing it restores the split. Repeat in
  a resized window; video stays above the hinge while typing.
- [ ] Book posture (hinge down the screen) with chat showing: video on one side,
  chat on the other, nothing across the hinge; with chat hidden or floating the
  video keeps the whole screen. Check an RTL language puts chat on the left.
- [ ] While half-folded: minimize/restore, PiP and back, rotate, close/reopen,
  switch streams, pinch zoom, double-tap chat, quality/speed/More popups.
- [ ] Settings → Player settings → Half-folded layout off: postures keep the
  normal layout. Phones without a hinge and Android TV are unchanged.

### Spoiler-free VODs

- [ ] Off (default): VoD seek bar, length, Past Broadcasts/Saved/Downloads
  durations and watched bars look as before.
- [ ] On: a VoD and a downloaded VoD hide the seek bar, position and length;
  swipe-to-seek shows only the new position; double-tap seek still works.
- [ ] On: Past Broadcasts, Saved and Downloads thumbnails hide the duration and
  watched bar. Live streams and clips play as before.
- [ ] On: the VoD download dialog shows no duration or end-time hint, and an end
  time past the VoD still shows the error; the player games list shows game
  names without positions or durations, and tapping a game still seeks.
- [ ] Known limit: the media notification and lock-screen controls can still show
  the length.

| Area | Required | Completed | Notes |
| --- | --- | --- | --- |
| App launches | [ ] | [ ] | |
| Navigation smoke test | [ ] | [ ] | |
| Live stream opens | [ ] | [ ] | |
| VoD opens | [ ] | [ ] | |
| Player closes/reopens | [ ] | [ ] | |
| Live -> live switching | [ ] | [ ] | |
| Old audio does not continue after switch | [ ] | [ ] | |
| Mini-player -> new stream | [ ] | [ ] | |
| Minimize / restore | [ ] | [ ] | |
| PiP/background behavior | [ ] | [ ] | |
| Playback speed display/control | [ ] | [ ] | |
| Quality menu/selection | [ ] | [ ] | |
| Chat-only/audio-only restore | [ ] | [ ] | |
| Gestures: brightness/volume/seek | [ ] | [ ] | |
| Floating chat: open/drag/resize | [ ] | [ ] | |
| Floating chat readability over video | [ ] | [ ] | |
| Portrait phone layout | [ ] | [ ] | |
| Landscape phone layout | [ ] | [ ] | |
| Wide/tablet layout | [ ] | [ ] | |
| Split-screen/resized window | [ ] | [ ] | |
| Stats screen | [ ] | [ ] | |
| Stats filters/charts | [ ] | [ ] | |
| Updater/changelog Markdown and actions | [ ] | [ ] | |
| Settings sections, moved toggles and search results | [ ] | [ ] | |
| Settings predictive back: hold, cancel and finish a back swipe on a sub-screen | [ ] | [ ] | |
| README/site screenshots render | [ ] | [ ] | |
| Icon/banner assets look correct | [ ] | [ ] | |
| No private account data exposed | [ ] | [ ] | |

### Download progress card

- [ ] Start a VoD download with chat: the card keeps its title readable, and the
  picture shows a small "Downloading: N% · Chat: N%" label with a bar along its
  bottom edge that fills as the download runs. No large text covers the card.
- [ ] Phone portrait with one and with two columns (Settings > UI > Portrait column count), and a
  wide landscape window: the label stays inside the picture, wraps to at most two
  lines, and the upload and download dates share a row or wrap without overlapping.
- [ ] Turn networking off mid-download: the label reads "Waiting for Internet
  connection" with no bar; turn it back on and the bar returns.
- [ ] Stop a download (Pending), queue a second one behind it (Queued), and start a
  live recording: the live card shows a moving bar without a percent.
- [ ] Move, convert and delete a finished download: each shows its percent and bar,
  and a finished card shows no label, no dim and both dates.
- [ ] Spoiler Shield on the channel: the reveal button stays usable on a
  downloading card.
- [ ] Scroll a long Downloads list while one item downloads: recycled cards don't
  keep another card's dates, title or Start/End labels.

### Startup profiling (performance stack)

- [ ] On physical hardware, compare cold startup with/without the saved profile
  using `baselineprofile/README.md`. Record raw timings/device/API/commit and test
  launch, navigation, first scroll and returning from background. Emulator profile
  generation alone does not establish a speedup.

### Media3 1.11.1 (performance stack)

- [ ] Default session service first: visible live/VoD video and usable quality,
  seek and speed controls. An advancing position alone cannot establish video.
- [ ] Stream switching, minimize/restore, close/reopen, PiP/background, rotation,
  gestures and floating chat: one current session, no stale frame/audio overlap.
- [ ] Repeat on the direct-bound custom ExoPlayer backend; check the platform
  MediaPlayer alternative still opens and switches correctly. Cover an older
  Android device as well as current Android, plus TV and foldable/window changes.

### Replay chat that keeps going

- [ ] VoD: watch until chat moves, turn the network off long enough for chat to run
  out while the video still plays from its buffer, then turn it on. Chat continues
  without seeking or reopening the player.
- [ ] Rewind a busy live channel through its recording and watch for at least 10
  minutes: chat keeps following the video, without repeated messages.
- [ ] Seek back and forward, change speed, pause for a minute, minimize/restore and
  use PiP during both: chat matches the new position and does not double.
- [ ] Watch a VoD to its end: chat stops normally. Go live returns to live chat.

### Portrait live rewind (performance stack)

- [ ] Portrait live player: the bottom-left rewind action opens the existing
  recording options. Check 360dp width, 200% text, RTL, uptime/viewer count and
  optional restart, seek-live, volume, compressor, audio-only and keyboard buttons.
  Rotate, minimize/restore and return from recording replay; controls stay readable.
- [ ] Choose "Watch last 3 minutes" on a channel that saves broadcasts:
  replay starts about 3 minutes behind live and replay chat follows; Go live returns
  to the live source with one audio stream. A stream under 3 minutes old starts at
  the beginning. A channel without recordings stays live and shows the message.

### Local rewind buffer

Turn on Player settings > Live > Local rewind buffer, then open a stream. Check
live and replay on the default player at both a high and low quality.

- [ ] Off (default): live and recording rewinds behave as before. A channel without a
  recording says so and mentions the setting. No `cache/live-dvr` folder appears.
- [ ] On, on a channel without a recording, after 2 minutes: Rewind > Watch last minute
  starts right away from about a minute ago, with no search message. Title reads
  "Replay · ...", seeking works across the saved range, and Go live returns to live.
- [ ] Ask for more than is saved on a channel without a recording: a toast says how much is
  saved and playback starts at the oldest video. With a recording, a request longer than
  the buffer and "Watch from beginning" use the recording as before.
- [ ] Watch a replay long enough to reach the live edge: it keeps following the stream,
  with no stuck-playlist error. Airplane mode for about 20 seconds at least a minute behind
  live: the replay keeps playing and carries on saving afterwards. End of stream, or
  airplane mode for over a minute: it plays what's saved, then returns to live with a message.
  Airplane mode first, then Rewind > Watch last minute: the replay starts from disk and is
  still playing after 30 seconds.
- [ ] Quality: change it during live, then rewind across the change. Pictures continue
  with no error. The replay's quality menu shows a sensible label or stays hidden.
- [ ] Replay controls: Download and Bookmark are hidden, Create clip isn't offered, the
  position isn't saved, and speed controls work.
- [ ] Chat in a local replay: on a stream that shows its chat in the picture, rewind 1 and 3
  minutes and compare. Seek both ways, pause for a minute, play at 2x and change the
  quality; chat follows each time without repeats. Go live shows live chat again.
- [ ] While rewound, send a message: it shows at once and only once. Polls and predictions
  still open. A message deleted, or a viewer timed out, before its moment never appears.
- [ ] Repeat in a very fast chat for 10 minutes, after losing the network for 30 seconds,
  after minimize/restore and PiP, with floating chat, and after switching to another channel.
- [ ] Minimize the player, open another channel's Chat tab for a minute, return and rewind: the
  first channel's chat is complete. While rewound, Disconnect stops chat and Reconnect continues it.
- [ ] Rewind then Go live repeatedly: it keeps the buffer. Stream switching replaces it.
  Close the player: `cache/live-dvr` empties within about 30 seconds. VoD or clip: at once.
- [ ] Minimize, restore, PiP, background and rotate during replay and at its end. A replay
  that ended while minimized returns to live on restore, never in the background. Let one
  end during background audio, then reopen the app: it returns to live.
- [ ] Kill the app during replay and reopen: no crash, and the leftover folder is removed
  by the next stream. Clear the app's cache from Android settings during live, then rewind
  after a minute: only the new video is offered. During replay: it returns to live.
- [ ] Under 1 GB free: nothing is saved, and rewinding falls back to recordings. Live
  playback stays unaffected, and the device's cache isn't cleared.
- [ ] Each buffer size holds roughly the stated time at 1080p. Disk use settles near the
  setting while live, and at most doubles during a long replay.
- [ ] ExoPlayer and MediaPlayer backends: no capture, and recordings still work. Switch to
  MediaPlayer with video already saved, then rewind: live carries on with a message, and
  disk use stays near the setting. Switch during a replay, then Go live: a message says the
  session is in use, with no claim of returning, and closing the player clears it.
- [ ] During a local replay, pick Audio only and leave the app so audio keeps playing. Clear
  the app's cache, wait for audio to stop, then return: it goes back to live with a message.
  Repeat, returning within about 10 seconds of the error: it still goes back to live, because
  a local replay has nothing to reload from.

### Spoiler Shield

- [ ] Long-press a stream in Top, Following, a category, search and a team, in normal and
  compact layouts. Protecting a channel or category updates every matching visible
  card; the channel, category, viewers and uptime stay readable.
- [ ] Long-press the channel name, avatar, category and a tag as well as the card.
  Single taps retain their navigation actions.
- [ ] Fling through a long list with protected streams: no protected preview or title
  ever flashes, including in recycled cards and on a slow network.
- [ ] The eye reveals one stream and hides it again; leaving the list hides it. Check
  TalkBack reads no hidden title, and the D-pad reaches the eye on TV.
  Compact cards keep the full 48dp eye inside their bounds with viewers and uptime,
  at normal/200% fonts and in RTL.
- [ ] Settings: Hide titles and Hide previews apply independently; unchecking a rule
  removes it, and open lists update on return. The list stays after an app restart.
  With Settings and the main app in separate windows, add a rule while the removal
  dialog is open: confirming removals must preserve that newly added rule.
- [ ] A protected live channel's page shows Title hidden until tapped, and its live
  notification has no title. Opening a protected stream plays normally.
  Change title protection while the channel page remains open: it updates without
  reloading; changing rules clears its temporary reveal.
- [ ] VoD and clip lists (Following, channel, category, search), bookmarks and
  downloads: use an item's ⋮ menu to protect its channel or category. Long-press keeps
  its usual action there (download, or delete for bookmarks and downloads). Title, preview,
  duration and watched progress hide on every matching card, the eye reveals one item,
  and fast flinging never flashes them, including a revealed preview on the next card
  it recycles into. Download a protected
  VoD and clip: the progress and finished notifications say Title hidden.
- [ ] Expiring rules: adding a rule asks how long. The list shows "until" with a date,
  "Until I remove it" shows none. Move the device clock past the date: the card shows
  again at its next bind, and the rule is gone from Settings.
- [ ] Settings > Spoilers > Protected channels and categories: Add a channel and Add a
  category search Twitch; pick a match or use the name exactly as typed. Cancel while
  a search is running closes immediately. Offline, the typed name is still offered,
  and a channel typed by its display name is protected too. Pick that channel from search with
  a time limit: one rule remains, and protection ends when the limit does.
- [ ] Player: open a protected live stream, VoD and clip. The title shows Title hidden,
  and tapping it reveals the title for that player only. The media notification and
  lock screen also say Title hidden. With Hide titles off, the title shows normally.
  Reveal a title, then let the streamer change it: the new title shows Title hidden.
  Repeat on a live title change, and with each backend (default, ExoPlayer, MediaPlayer).
  Protect a channel from a list while its player is minimized: restoring shows Title
  hidden. The notification keeps the title it started with until the stream next starts.
  Protect a category, then let the streamer change title and category to an unprotected
  one and press Restart: the notification shows the new title, never the old one.

### Safer sign-in

- [ ] With an account signed in before clip permission existed, start Create clip and
  accept sign-in. Press Back on the login screen: still signed in, Following still
  loads, nothing restarts, and playback continues if it was playing.
- [ ] Complete it with the same account: no restart, the current sign-in continues
  and its features work. Scroll on through Following loaded before signing in: more
  channels still load. The old token is revoked the next time the app starts or on Log out.
  If that request fails, the next app start tries again.
- [ ] Complete it with a different account: the app restarts on the new account.
- [ ] Log in and Log out from the menu behave as before, including restart.
- [ ] Network cancellation: airplane mode or a stalled connection during sign-in shows
  an error within about 20 seconds, on OkHttp, Cronet and HttpEngine. Leaving the
  screen cancels at once, and a later sign-in works normally.

### Leaving sign-in for another app

Launcher entry `ui/main/LaunchActivity.kt`
(`.agent/plans/active/2026-11-15-sign-in-app-switch.md`).

- [ ] Start Log in, enter the password, and when Twitch asks for a code, open an
  authenticator, SMS or email app. Return with the ThystTV home-screen icon: the
  code page is still there and the sign-in completes. Repeat returning from Recents.
- [ ] Same from Settings: press Home, tap the icon, Settings is still open; Back
  returns to the main screen.
- [ ] Rotate, fold/unfold, resize in split screen and switch dark mode during
  sign-in: the page and anything typed stay.
- [ ] With Appearance → Follow system on, switch system dark mode from Quick Settings
  during sign-in (#118): the screen's own buttons, text, status and navigation bar
  icons change to the new theme at once, and the page and anything typed stay. The
  open Twitch page keeps its colors until it loads its next page (Twitch picks its
  theme once per load). Repeat in both directions, and on the device-code (TV) screen.
- [ ] Cold start from the icon after a reboot or force stop: the main screen opens
  once (no extra screen in Back), with the same splash and timing as before.
- [ ] With a stream playing in PiP, tap the icon: the player returns to full screen
  without restarting or doubling audio. With it minimized, the icon returns to the
  same screen with the mini-player. Notification taps and twitch.tv links open as before.
- [ ] Android TV: the launcher row opens ThystTV and returns to the open screen.
- [ ] After an update from 1.6.0, the home-screen icon still opens ThystTV (some
  launchers re-link the icon to the new entry; none should drop it).
- [ ] Optional: start sign-in, open another app, run `adb shell am kill com.tzii.thysttv`
  and return from Recents. The screen restarts at the first step; a Twitch web
  session that was already signed in continues without the password again.

### Create clip

- [ ] Signed in after this version: More > Create clip on a live channel opens options
  while video and audio keep playing. Create shows Clip created. Share sends a working
  link; Edit opens Twitch's editor; the clip contains the moment just watched.
- [ ] Title and length: a title up to 100 characters and lengths of 5, 30 and 60
  seconds appear on the published clip. A blank title uses Twitch's default. Reopening
  the dialog remembers the last choice. A title Twitch rejects reopens the dialog with
  the rejection message, keeping what was typed.
- [ ] Player button: off by default. Turn on Create clip in Player buttons settings and
  it appears in the live player only, in portrait and landscape, and matches the More
  action. Check 360dp width and 200% text with the other optional buttons on.
- [ ] Signed in from an earlier version: Create clip offers sign-in; cancelling it, or
  leaving the login screen, keeps the sign-in and playback. Finishing with the same
  account retries the clip automatically with no restart. A different account restarts
  the app on that account. Check background audio.
- [ ] Android TV: Create clip shows a code to approve on another device. The TV's sign-in
  doesn't change, and the clip then works. A later clip reuses the grant; after about
  4 hours it refreshes without a new code. Check D-pad through the dialog and slider.
- [ ] Refusals: subscriber/follower-only clips and clips disabled show a readable
  message and playback continues; 503 says temporarily unavailable. Repeated
  Create clip taps while processing show feedback without duplicate requests.
- [ ] Tap, then minimize or enter PiP: nothing opens until the player is maximized.
  Rotate during the wait: one result only. Close the player: no late dialog.
- [ ] After Clip created is already visible, minimize, enter PiP or background
  the app. Returning to the full player restores its links. Close/Back/outside,
  Edit and Share acknowledge it, so it does not reopen after a later return.
- [ ] Clip created lists Watch clip, Copy link, Share and Edit on Twitch. Watch clip
  closes the dialog and plays the new clip in the ThystTV player in place of the live
  stream, with its channel and the title you gave it (none if you left it empty). Copy link copies the twitch.tv clip link (a toast
  below Android 13), keeps the dialog open, and Watch or Share still work after it.
  Icons and labels read in light and dark themes. Android TV hides Copy link; D-pad
  reaches every row and Close.
- [ ] On a slow connection, tap Watch clip, then close the player or open another
  stream before the clip starts: the clip does not open over it, also if you change the
  system font size or dark mode while it loads. Two quick Watch taps on different clips
  play only the second.
- [ ] Clip links: open a `clips.twitch.tv/<slug>` link, a `twitch.tv/<channel>/clip/<slug>`
  link and a `clips.twitch.tv/embed?clip=<slug>` link from another app. Each plays the clip
  with its channel name, chat replay and Watch full video (when the VoD still exists).
- [ ] Older clips: with the default quality at 720p60, open a popular clip from an earlier
  year (channel > Clips > All time). It plays at 720p, and the quality menu lists its
  qualities without a frame rate.
- [ ] Recording replay, local replay, VoDs, clips and downloads do not show Create clip;
  hiding it in Player menu settings works. Check OkHttp, Cronet and HttpEngine network
  libraries, and that a stalled connection gives up instead of waiting indefinitely.

### Long titles in the player

- [ ] Live, VoD and clip with a title of 100+ characters: the line in the controls is
  readable and ends with an ellipsis; tapping it shows the whole title. Check portrait,
  landscape, 200% text and a tablet.
- [ ] Close it with the button, Back and a tap outside. Minimize, enter PiP and switch
  streams with it open: it goes away and playback continues.
- [ ] A Spoiler Shield title: the first tap reveals it, the second opens it.
- [ ] Android TV: the title can be reached with the D-pad on live, VoD and clips; OK opens
  the whole title and Back closes it.

### VoD chapter shortcut

- [ ] With Chapters enabled in player buttons, open a VoD that changed categories. In portrait and landscape, Chapters opens the existing chapter sheet and selecting a row seeks. Check Android TV focus, compact and wide phone layouts, and 200% text.
- [ ] A VoD with no chapters leaves the action hidden. Disable the player button and enable Chapters in More; the action is reachable there.
- [ ] Spoiler-free mode hides chapter times and durations as before. Check live and VoD, switching, minimize/restore, close/reopen, PiP/background, speed/quality, gestures and floating chat.

### VoD seek previews (performance stack)

- [ ] Finished online VoD: drag slowly, quickly and across sprite-sheet boundaries;
  preview time follows the thumb, stays within the player at both ends and vanishes
  on release/cancel. Playback seeks once on release as before.
- [ ] Check compact portrait, landscape, tablet, RTL, enlarged fonts and TV D-pad.
- [ ] Missing/processing storyboards and offline networking leave seeking usable.
  Spoiler-free VoDs, downloads, clips, live and live rewind show no preview.
- [ ] Minimize/restore, close/reopen, switch VoDs/live streams, rotate and enter/leave
  PiP/background during a drag. No old preview or image request survives.
- [ ] Live/VoD playback, speed/quality, gestures and floating chat remain usable.

### Muted VoD parts

- [ ] A VoD with muted parts shows them in red on the seek bar in portrait,
  landscape and on a tablet, and the sound drops out where the red starts and
  returns where it ends.
- [ ] The scrubber stays visible while playing and dragging across a red part, and
  seek previews still line up with the thumb.
- [ ] VoDs without muted parts, live streams, clips and downloads show no red.
  Spoiler-free VoDs still hide the whole bar.
- [ ] Switch from a VoD with muted parts to one without, minimize/restore,
  close/reopen and rotate: marks belong to the current video.
- [ ] Android TV: the bar can still be focused and moved with the D-pad.

### Floating chat redesign

Landscape phone and tablet, live stream and VoD, dark and light app theme, on
bright and dark video. Repeat the core rows with an RTL language.

- [ ] Fresh install: the first floating chat opens top right on Shade. A chat
  whose opacity was set before keeps that value (0 shows Clear).
- [ ] Aa: Clear, Shade and Solid switch at once without reconnecting chat
  (history stays). Clear shows only text; it stays readable on white and busy
  video, emotes included. Text size and Bold apply to existing lines.
- [ ] Settings → Chat: the opacity slider, text size, Bold, Fade old messages
  and Reply bar change an open floating chat live after returning to the player.
- [ ] Controls hidden: the pill shows and there is no resize grip on the
  card. Drag from the top band moves the card 1:1 under the finger,
  goes flush against all four usable edges (never leaves the screen, never stops
  short), and stays at the exact drop spot with no snap or bounce. Dragged to
  the top, chat text reaches the top edge of the screen with no dead band. The
  chat fills the card under the band: a tap there still opens the top chat
  line's message actions and closes a poll, prediction or raid card; the faint
  pill bar may lie over the status strip text but stays readable. Pressing and
  holding the band, then dragging, moves the card without popping a chat line's
  tooltip. In a busy chat that is still scrolling, a drag from the band moves
  the card every time. With the controls shown, two fingers on the card
  (header plus grip) move or resize it as one gesture, never both. Resizing a left-side card with
  a second finger handed over does not jump.
- [ ] Controls shown: the top header (optional compose, Aa, close) appears
  over the top of the chat without moving, fading or hiding the card, and the
  chat does not shift when the controls show or hide. Dragging by the header (including starting on Aa or close) moves the
  card without firing the button, while a tap presses it, also a slow one. A tap
  on the header's empty part reaches the chat under it (the top line's actions,
  a raid card). Known trade-off: a poll, prediction or raid card's close button
  sits under the header's close, so while the controls show that spot closes
  floating chat; with the controls hidden it closes the card. The corner resize
  grip fades in with the header and out with it.
- [ ] Gesture navigation: with the card flush against the left or right edge,
  a drag that starts on its top band (or header) right at the edge moves the
  card instead of going back. A chat scroll lower down at the edge may still
  trigger back, like any app.
- [ ] Resize: with the controls shown, the corner grip resizes live, and a
  resize keeps going if the controls hide mid-gesture, keeping the outer edge fixed and clamping to min/max size and
  usable bounds; flipping the card to the left side moves the grip to the
  bottom-right corner. It saves on release; a plain tap on the grip does
  not shrink a saved size on a short screen. Two fingers on the card do not
  resize it (there is no card pinch).
- [ ] Controls toggling mid-gesture: start a drag or resize, toggle controls on
  or off, and finish the gesture — it completes cleanly and saves without
  jumping or getting stuck.
- [ ] Start a drag, put a second finger down and lift the first: the card
  follows the second finger without jumping.
- [ ] With the card open, open Quality, Speed, More and Aa: each menu draws
  above the card, and every chip and close button can be tapped. In landscape Aa
  opens beside the card on the video side first so changes are visible live.
- [ ] Brightness, volume, seek and speed swipes: the card fades back to 25%
  while the gesture slider shows and returns when it clears. A tap or chat swipe
  does not fade it.
- [ ] Position memory: move and resize chat on channel A, open channel B (starts
  where A left it), move it, return to A (A's place). Upgrading from 1.7.0
  migrates a channel's old pixel position cleanly once.
- [ ] Rotation, split-screen resize, camera cutout on either side (including
  draw-behind-cutouts) and three-button navigation: the card re-places from
  saved fractions and stays clamped inside the usable area; short screens trim
  oldest lines first.
- [ ] RTL language: dragging, resizing, grip placement and saved position match
  the physical side of the screen and do not jump when resized.
- [ ] Fade old messages on: lines fade after 10 seconds and return with the
  controls, while scrolled back, touching or typing.
- [ ] Signed in on a live stream: header keyboard button opens the message box
  for one message and closes after sending or leaving it empty. Reply bar on:
  box stays open and the grip sits just above it (and above a "Replying to"
  line), never over the text field, Send or Emotes, and still resizes. Closing
  or sending a reply lowers the grip back onto the box. Widening the card with
  the keyboard up keeps its saved height and spot once the keyboard closes. With the
  emote menu open on a short card the grip may hide until the menu closes. Keyboard clamps the card above the keys and restores its position
  when closed; on a short landscape phone the card shrinks to fit above the keys
  and restores when closed. Copy and Reply from message actions open the box.
  Signed out or VoD: no keyboard button.
- [ ] Light app theme: the message box, its hint, icons and reply preview read
  as white on the dark card; names keep readable colours on the card.
- [ ] More menu while floating: the chat bar item shows and toggles the Reply
  bar; "Hide chat" (if enabled in Settings) hides the floating card.
- [ ] Hide the floating chat and, during its fade, switch to the sidebar, rotate
  to portrait, minimize or enter PiP: the sidebar shows its chat, never an empty
  panel, and no stale card remains.
- [ ] Clear: painted names (gradient and image paints) are outlined like the
  other text and show no box; emotes draw once, without a dark double. Painted
  names in message and reply dialogs look as before.
- [ ] TalkBack: the card offers move left/right, larger and smaller actions.
- [ ] Minimize / restore, PiP, portrait, close / reopen, stream switching:
  minimize hides the card immediately and maximize fades it back in at its saved
  place; PiP hides and restores it; portrait docks it to sidebar; no empty card,
  duplicate chat, or stale card over the mini-player.
- [ ] Sidebar ↔ floating ↔ hidden by double tap, chat button and swipe; pinch
  during a double tap still restores the previous mode. Tabletop docks the chat
  and floats it again after unfolding.
- [ ] Live/VoD playback, stream switching, speed/quality, all gestures and
  system animations off (animator duration scale 0) remain usable.

### Optional chat in picture-in-picture

- [ ] Setting off: normal video-only PiP for live/VoD/clip on every backend.
- [ ] Enable the option over an already running portrait live player. Home shows
  video above readable, updating chat in a portrait PiP window. Resize, move,
  stash, play/pause and restore; no input, emote, poll/status or scroll overlays.
- [ ] Return with a typed draft/reply/emote panel open. Normal chat/input state
  returns without sending or clearing the draft. Repeat entry/exit and rotate.
- [ ] Landscape, minimized, disabled/hidden/unavailable chat, floating chat,
  hinge-split layouts, VoD, clips and TV retain video-only PiP. Cast cannot enter
  PiP. Test settings changes before entry and view recreation while in PiP.
- [ ] Repeat minimize/restore, stream switching, close/reopen, background/lock,
  speed/quality, gestures and floating chat. Check Android 8–11 manual entry and
  Android 12+ gesture auto-entry on physical devices.

### Optional Google Cast

- [ ] With Cast off, default live/VoD/clip/download playback and controls match the
  local player. With Cast enabled, test Google Play services absent/unavailable.
- [ ] On real hardware (Chromecast/Google TV) on the same network: discover,
  connect, play live and clip, pause, seek a clip and change speed. Live must
  keep playing on the TV (issue #60), not load and stop. Cast with Auto and with
  a fixed quality (for example 480p): the TV uses the best or the chosen variant.
  Also start casting from chat-only and enhanced-broadcasting (HEVC/AV1) channels.
- [ ] Cast from a VoD: the phone explains it plays only on this device and keeps
  playing locally. Switch live/live and open a VoD while casting: the phone
  offers "Stop casting and play here". Cancel closes the new screen and keeps the
  session connected (the TV is idle if the VoD was opened from the casting
  player). Stop casting ends the session and plays the VoD on the phone at its
  resume position, or at the link's timestamp with saved positions off. Leave
  the app while the offer is open and return: the offer appears again. Retain a
  session after closing the app, reopen, open a VoD and decline: the TV keeps
  playing and no VoD position changes. A download opened while casting, with
  the receiver playing or idle, gets the same offer: Stop casting plays it on the
  phone from its saved position, Cancel keeps the TV as it was.
- [ ] Connect to an idle receiver (nothing playing), then start a live stream:
  the TV starts playing on its own within a few seconds and the phone does not
  fall back. Repeat while the TV is playing another stream.
- [ ] Disconnect: one local player resumes the same paused/playing VoD position
  and speed, or the live edge, using normal quality and HTTP configuration.
- [ ] Background/lock/restore the phone, minimize/restore, rotate, lose/recover
  sender and receiver networks, close/reopen, close from the notification and
  remove the task. No duplicate audio, stale route dialog or orphaned receiver.
- [ ] Keep casting after closing the app: off (default), backing out of the app or
  removing the task stops the receiver. On, both leave receiver playback running
  with a working media notification (pause/play/stop); local-only playback and an
  empty receiver session still close normally. Reopen the app and start another
  stream: it replaces the receiver media without a second player.
- [ ] Repeat local speed/quality, gestures, floating chat and system PiP. Cast is
  currently supported only by the default Media3 session backend.

### Receiver stop after leaving ThystTV

- [ ] On a physical Cast receiver, enable Keep casting after exit. Start a live channel, leave ThystTV and confirm the receiver keeps playing. End casting from the receiver and again from Android Cast controls in separate runs. The phone stays silent and no local item is left in the media notification.
- [ ] Repeat leaving via the app's exit and by removing the task. Reopen ThystTV and open a different stream while still casting; with its player open, ending the receiver session follows the ordinary phone handoff. Check the existing Stop casting actions.
- [ ] With Keep casting after exit enabled, leave while a replacement source is starting on the receiver, then end the receiver session. Check the phone stays silent. Repeat through sign-out while casting and check the receiver can still be stopped.
- [ ] Check live and VoD, switching, minimize/restore, close/reopen, PiP/background, speed/quality, gestures and floating chat. Confirm foss local playback behaves as before.

## Evidence

Screenshots, videos, logs, or APK links:

-

## Known Issues / Deferred QA

-


## 1.3 release checks

- [ ] Landscape, maximized player, double-tap chat and floating chat enabled: from
  each of hidden, sidebar and floating chat, tap once and immediately begin a
  two-finger pinch (first finger lands within the double-tap interval). After the
  scale threshold is crossed, chat must return to its starting mode, in the same
  container, with the correct player width and chat icon. Verify it stays restored
  after animations settle and both fingers lift; repeat with a cancelled pinch.
- [ ] Repeat from hidden/sidebar with floating chat disabled. A normal double tap
  must still advance one mode; a normal pinch must leave chat unchanged. Reopen
  playback and confirm the saved chat-open choice was not changed by the pinch.

- During an updater download, cancel/retry and rotate/background/restore; one current
  attempt should remain and stale work must not launch an installer.
- Interrupt a transfer and verify retry/browser recovery. Deny/grant install permission;
  cancel/confirm the OS installer without an automatic reopening loop.
- Check Markdown, action reachability and scrolling at 200% text and in resized windows.
- Process death requires a fresh explicit attempt; do not expect download resumption.
- Test an exact signed 1.3 APK upgrading official 1.2.1, retaining data and migrating
  landscape display mode. Repeat the player, gestures, floating chat, Stats and launcher
  matrix on that same candidate. See RELEASE_1_3_REVIEW.md and RELEASE_PROCESS.md.

### Stop casting outside the player

- [ ] Start Cast on real hardware. Open Settings: Stop casting is at the top. Tap it: the receiver stops, the row disappears, nothing plays on the phone, and the player closes when you go back.
- [ ] While casting, the expanded media notification shows Stop casting after rewind, play/pause and forward; on Android 13+ the media controls in the shade and on the lock screen show it too (Android 12 and older lock screens show only the three). Tap it with the player maximized, minimized, with ThystTV in the background, and after Keep casting after closing the app: the TV stops, nothing plays on the phone, the notification goes away, and the player closes instead of restarting the stream. Once playback is back on the phone (disconnect from the Cast dialog), the button is gone.
- [ ] Stop casting from the notification with the player open in the background, then end ThystTV's process (`adb shell am kill com.tzii.thysttv`) and reopen it: the player stays closed and nothing plays.
- [ ] Repeat after closing the player with Keep casting after closing the app on, and after reopening ThystTV with retained receiver playback. Repeat in wide Settings and with a TV remote.
- [ ] Disconnect/reconnect externally while Settings is open; the row tracks the session. Return after background and rotation; no duplicate callbacks.
- [ ] VoD opened during Cast still offers Stop casting and play here; cancel preserves the receiver, accept resumes the VoD locally.
- [ ] Casting strip: with Keep casting after closing the app on, close the player and reopen ThystTV. Above the bottom navigation, "Casting to <device>" shows the channel and title. Tap the strip's Stop: the TV stops, the strip goes away and nothing plays on the phone.
- [ ] Repeat, but tap the strip: the Cast dialog opens (volume, pause, Stop casting, Disconnect). Volume and pause work. Tap Stop casting: the TV stops, the strip goes away and nothing plays on the phone. Repeat with Disconnect: the same (here it stops the TV too).
- [ ] Casting, open a VoD and Cancel the offer: the strip appears for the session (idle if the VoD was opened from the casting player); Stop ends it. Open a stream from the strip's screen: the strip hides while the player (full or minimized) is open, and returns when the player closes without ending the session.
- [ ] Strip layout: portrait and landscape phone, tablet, gesture and three-button navigation, all tabs hidden, RTL, 200% text, light and dark theme. It never covers list content or the minimized player. Disconnect from the TV's side: the strip disappears.
- [ ] Strip with a TV remote (Google TV or the emulator's D-pad): down from the list reaches the strip's Cast and Stop buttons, both show a focus outline and work; note whether up from the bottom bar skips the strip.
- [ ] Cast off or unavailable: no row, initialization, crash or change to local live/VoD playback. Check switching, minimize/restore, close/reopen, PiP/background, quality/speed, gestures and floating chat.

### Clip download duration

- [ ] Download a clip from a channel, category and the player. Its Downloads length matches the clip; play it offline and check replay chat.
- [ ] A clip with no known length hides its duration instead of showing 00:00. Existing zero-length metadata is hidden; re-download to populate it.
- [ ] VoD segment download lengths, source offsets, watched bars and spoiler hiding remain correct.
- [ ] Player download entry smoke: live and VoD playback, stream switching, minimize/restore, close/reopen, PiP/background, speed/quality, gestures and floating chat remain usable.
- [ ] A clip with no source VoD offset shows no Start/End labels; a known zero offset still shows 00:00. Legacy negative offsets are hidden.
- [ ] With Download chat on, create a clip on a live channel, tap Watch clip and download it at once. The download finishes as Downloaded without replay chat instead of failing or staying in Downloading. Once Twitch reports the clip's VoD offset, downloading it again from the channel's Clips tab saves replay chat.
- [ ] With Download chat on, download a clip whose VoD was deleted: it finishes as Downloaded, not Pending.

### Portrait live controls at the video edge

- [ ] Force stop and open a fresh live stream in portrait: rewind/volume/fullscreen actions stay at the video bottom, uptime/viewers share the same bottom row, and play/pause stays centered.
- [ ] Enable optional buttons and use enlarged text/long stats; the bar can scroll horizontally, but never creates a second row; all actions and full stats remain reachable, with fullscreen pinned. Check RTL and compact/wide windows.
- [ ] Let uptime/viewer count update, switch streams, hide/show controls, rotate, minimize/restore, close/reopen and enter/exit PiP/background. No stale row or displaced play/pause.
- [ ] Live and VoD playback, speed/quality, gestures and floating chat remain usable. Check TV remote focus; no phone geometry is imposed on landscape TV.
