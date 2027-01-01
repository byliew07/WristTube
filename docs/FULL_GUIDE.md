> **这是完整说明（较长）。返回精简主页：[README](../README.md)**
>
> **Long-form guide. Back to the compact homepage: [README](../README.md).**

<h1 align="center">WristTube · 腕上放映室</h1>

<p align="center"><em>A tiny YouTube client for your wrist. · 装在手腕上的 YouTube。</em></p>

<p align="center">
  <a href="#english">English</a> · <a href="#zh">简体中文</a>
</p>

<p align="center">
  <a href="https://github.com/byliew07/WristTube/releases/latest"><img alt="Download latest APK" src="https://img.shields.io/badge/download-latest%20APK-FF6B4A?style=flat-square&logo=github"></a>
  <img alt="Android 8.1 / API 27" src="https://img.shields.io/badge/Android-8.1%20%2F%20API%2027-3DDC84?style=flat-square">
  <img alt="Java 8" src="https://img.shields.io/badge/Java-8-ED8B00?style=flat-square">
  <img alt="320 × 360" src="https://img.shields.io/badge/UI-320%20%C3%97%20360-FF6B4A?style=flat-square">
  <img alt="APK ~6.1 MB" src="https://img.shields.io/badge/APK-~6.1%20MB-FF6B4A?style=flat-square">
  <img alt="Version v0.6.1" src="https://img.shields.io/badge/version-v0.6.1-FF6B4A?style=flat-square">
  <img alt="Personal beta" src="https://img.shields.io/badge/status-personal%20beta-6B7280?style=flat-square">
</p>

<p align="center">
  <img src="assets/banner.png" alt="WristTube — a lightweight YouTube client for Android smartwatches running Android 8.1+" width="100%">
</p>

<a id="english"></a>

## English

**WristTube** is a lightweight, full-screen YouTube client for **Android smartwatches**. It is built to run on **Android 8.1 (API 27) and newer** without Google Mobile Services — including older watches that official YouTube no longer supports. The UI is drawn on a 320×360 virtual Canvas and scaled to the watch's display, and the app is pure Java: no AndroidX, no Compose, no GMS. The APK is about **6.1 MB**, most of which is the bundled Noto Sans SC subset that gives Chinese a consistent default font.

> [!NOTE]
> **Status — personal beta, v0.6.1.** Built for Android 8.1+ smartwatches; developed and tested on a 小天才 Z8 (armeabi-v7a, 320×360). This is a hobby project, not an official YouTube client.

> [!IMPORTANT]
> **The OAuth client secret stays on the server.** Google sign-in in the public build works through a small OAuth proxy (Google Apps Script) that performs the device-code and refresh-token exchanges. The client secret is held only in that private backend; the APK and this repository contain no Google OAuth credential. The app's proxy URL + shared app key are in `oauth_proxy.json`; that shared key is a public app identifier, not a confidential secret.

**New in v0.6.1:** a reading-comfort and player pass. The comments page has a phone-style large type layout; a long comment collapses to six lines and expands or collapses in place with a tap (no extra button). The video player now uses the whole screen as a stage while keeping the complete video at its native aspect ratio, with the top and bottom controls layered over the video. Controls are larger and auto-hide after 5 seconds; a tap on the video shows or hides them. Audio mode drops the top "Now listening" label, moves the cover/title block up and gives the title and artist more room. Settings adds a Font choice — bundled Google Sans Flex + Noto Sans SC, or the watch's system font — and its cards grow automatically to fit their copy. The old progress-bar tick marks have been removed. Noto Sans SC is bundled under the SIL Open Font License; see Credits.

### Download

[**Download the latest APK from GitHub Releases →**](https://github.com/byliew07/WristTube/releases/latest)

- `WristTube-v0.6.1.apk` — ~6.1 MB, debug-signed, minSdk 27 (Android 8.1), no GMS required.
- Google sign-in works out of the box through the WristTube OAuth proxy. **Note:** the OAuth app is in Production but not yet Google-verified; the consent screen may show an “unverified app” warning, and the lifetime user cap is 100 until verification is complete.
- Install with ADB: `adb install -r WristTube-v0.6.1.apk`. Sign-in is optional — browsing, search, recommendations and playback work without an account.

### At a glance

| | |
|:--|:--|
| **Platform** | Android smartwatches · Android 8.1+ (API 27+) · armeabi-v7a · no GMS |
| **Display** | Canvas UI designed on a 320×360 base and scaled to the watch's screen |
| **Tested on** | 小天才 Z8 · Android 8.1 · 320×360 |
| **UI** | 100% custom Canvas drawing · dark theme · coral accent |
| **Stack** | Java 8 · Android framework only · no AndroidX / Compose / GMS |
| **Package** | `com.wristtube.app` · v0.6.1 (versionCode 22) · debug-signed |
| **Google sign-in** | Device-code OAuth via an Apps Script proxy · client secret server-side |
| **Build** | Python orchestrator → `aapt2` + `javac` + `d8` + `apksigner` |

### Highlights

- ⌚ **Made for Android 8.1+ watches** — a full YouTube client for older Android smartwatches without GMS. The Canvas UI scales to the watch screen, so it is not tied to one brand or model.
- 🔐 **Google sign-in without GMS** — standard OAuth 2.0 device-code flow (“TVs and Limited Input devices”). The app shows a code, you approve it on your phone, and it receives read-only access to your YouTube subscriptions and liked videos. Since v0.5.3 the token exchanges run through a small server-side proxy, so the OAuth client secret never ships in the APK.
- ✨ **A home feed built from your interests** — seeds are taken from your liked videos and local watch history; related videos are fetched from Invidious, deduplicated, and shown as a feed of up to 24 large-cover cards. Logged-out first launch falls back to generic content.
- 🧭 **Details that swipe like pages** — Channel, Comments and Up Next live in a custom pager with 1:1 finger tracking, peeking neighbour pages, rubber-band edges and a 220 ms settle. The watch's system `SwipeDismissLayout` is disabled reflectively so horizontal drags belong to the app. Comments use a large, phone-style single-column layout; long comments expand or collapse in place with a tap, and comments that are turned off or unavailable are reported as such rather than as a generic error.
- ▶️ **Video playback that copes with real life** — Auto (~360p), 240p, 360p and 480p progressive quality choices (closest available stream is used), resume positions, auto-play, ±10 s seeking, draggable progress, a buffering spinner, direct-stream probing, and automatic fallback to a local Invidious proxy when a `googlevideo` URL is rejected. The player stage fills the screen while preserving the complete video aspect ratio; controls sit over the video, are sized for comfortable taps, and auto-hide after 5 seconds.
- 🖼️ **Honest thumbnails** — while a video's real cover is still downloading, cards show a neutral image placeholder instead of an unrelated stock photo. The correct thumbnail replaces it as soon as it arrives.
- ⚡ **Cached covers and feeds, bounded waits** — memory + disk thumbnail cache (24 MB cap); a failed thumbnail is retried after 60 s; the last successful home and Popular feeds are cached locally and appear instantly on the next launch, staying visible offline if refresh fails; search has a 22 s total budget, subscriptions 15 s and trending 20 s, so a dead Invidious instance can no longer stall the app for a minute.
- 🎧 **Listening mode with system controls** — a dedicated audio page with an expandable cover, a ring progress indicator, a queue with previous/next history, and a foreground-service background mode that keeps audio playing when you press Home or turn the screen off. The cover and title block sit high enough that the artist never crowds the play button. A MediaSession and MediaStyle notification add previous / play-pause / next on the notification shade and lock screen. Playback requests AudioFocus and pauses when headphones are unplugged or another app takes over, resuming after a transient interruption.
- ⚙️ **Settings that actually work** — a full-page picker for Auto (~360p), 240p, 360p and 480p quality (applies to new playback); an opt-in Wi-Fi-only guard that blocks playback on mobile data; a toggle for autoplay; a Font choice between the bundled default and the watch's system font; and an interface that switches immediately between 中文 and English. Settings cards measure their subtitles and grow instead of letting text spill outside.
- 👍 **Likes that stick locally** — tapping Like on the details page is saved on the watch and restored when you return to the video. It is not yet written to YouTube or merged into the Liked list.
- 📱 **Channel page made for thumbs** — v0.5.2 turns the channel tab into a vertically scrollable page: a 108 px avatar, 19 px channel name, and four 60 px-tall action capsules with generous spacing.
- 🗂️ **A compact library** — search, subscriptions, history, local watch later, and liked videos all use the same big-cover card language. History tracks progress so you can continue where you stopped.
- 🪶 **Lean dependencies, larger font footprint** — no AndroidX, Compose, image-loading library, analytics SDK or bundled runtime. The APK is about 6.1 MB, most of which is the bundled Noto Sans SC subset; the rest is code, Google Sans Flex, icons and a handful of placeholder photos.

### Screenshots

All images below are real captures of the English interface on a physical 小天才 Z8 at 320×360. The screens changed in v0.6.1 (home, video player, audio, comments and settings) are fresh v0.6.1 captures; the remaining screens were captured on the same watch at v0.6.0 and their layout is unchanged. Click the gallery to open it at full size.

<p align="center">
  <a href="screenshots/contact-sheet.png"><img src="screenshots/contact-sheet.png" alt="WristTube English gallery: home, Popular, Browse, search results, video player, audio mode, channel, channel actions, comments, up next, subscriptions, history, liked videos, settings, video quality, playback options, fullscreen player, expanded comments, expanded audio cover and the font option" width="100%"></a>
</p>

The channel page, top and scrolled:

| Channel page — top | Channel page — scrolled |
|:--:|:--:|
| <img src="screenshots/07-channel.png" width="300" alt="Channel page top: large avatar, name, subscriber count and subscribe button; Like and Watch later capsules visible"> | <img src="screenshots/08-channel-actions.png" width="300" alt="Channel page after scrolling: Watch later, Download and Share capsules"> |
| 108 px avatar on the left; name, subscriber count and subscribe button on the right. | Scroll down for Watch Later, Download and Share; the top bar and pager dots stay fixed. |

### Under the hood

```mermaid
flowchart LR
    WATCH["Android smartwatch<br/>Android 8.1+ · no GMS"] --> UI["WatchView<br/>custom Canvas UI"]
    UI --> MAIN["MainActivity<br/>lifecycle · players · pager"]
    MAIN --> AUTH["GoogleAuth<br/>device-code flow"]
    AUTH --> PROXY["Apps Script OAuth proxy<br/>client secret server-side"]
    PROXY --> GOOGLE["Google OAuth<br/>device + token endpoints"]
    AUTH --> YT["YouTube Data API v3<br/>read-only"]
    MAIN --> INV["Invidious instances<br/>search · metadata · streams"]
    INV --> MEDIA["VideoView / MediaPlayer"]
    MAIN --> MEDIA
    MAIN --> BG["BackgroundAudioService<br/>foreground service"]
```

- **UI** — [`WatchView.java`](../wristtube-app/src/com/wristtube/app/WatchView.java) owns every screen: layout, hit testing, momentum scrolling, the three-page pager, and all Canvas drawing. There are no XML layouts. User-facing strings are chosen at draw time through [`I18n.java`](../wristtube-app/src/com/wristtube/app/I18n.java), so the language switch applies immediately.
- **Playback** — [`MainActivity.java`](../wristtube-app/src/com/wristtube/app/MainActivity.java) coordinates `VideoView`/`MediaPlayer`, the audio queue and back/forward stacks, progress persistence, the foreground service, and error recovery. If audio is playing but the first video frame has not rendered after 4.5 s, a watchdog rebuilds the player once at the current position.
- **Data** — [`Backend.java`](../wristtube-app/src/com/wristtube/app/Backend.java) talks to a list of public Invidious instances with fallbacks for search, recommendations, comments, channel data and streams. Direct `googlevideo` URLs are probed first; a failing URL moves to the local proxy path of an instance.
- **Auth** — [`GoogleAuth.java`](../wristtube-app/src/com/wristtube/app/GoogleAuth.java) implements the device authorization grant, token refresh, revocation, and read-only YouTube Data API calls. When `assets/oauth_client.json` is present it talks to Google directly (handy for local builds); otherwise it uses `assets/oauth_proxy.json` and sends JSON actions (`start`, `poll`, `refresh`, `revoke`) to the proxy.
- **OAuth proxy** — a private Google Apps Script Web App holds the client id/secret, validates the shared app key, relays Google's device-code/token responses, and never logs or stores tokens. The public repo ships only the proxy URL + shared key; the client secret exists only in the Apps Script project. Server source: [`backend/apps-script/Code.gs`](../backend/apps-script/Code.gs) · deployment notes: [`backend/README.md`](../backend/README.md).
- **Persistence** — [`Prefs.java`](../wristtube-app/src/com/wristtube/app/Prefs.java) stores history, local watch later, persistent local likes, recent searches, settings, playback positions, the home/Popular feed cache (up to 32 cards each) and OAuth tokens in app-private `SharedPreferences`. Feed caches contain card metadata only, never tokens or stream URLs, and are cleared on sign-out.
- **The swipe mystery** — the watch framework replaces `android.R.id.content` with `com.android.internal.widget.SwipeDismissLayout`, which intercepts horizontal swipes and finishes the activity before `onBackPressed` can help. `MainActivity.disableSystemSwipeDismiss()` finds that view and calls `setDismissable(false)` through reflection; after that, the custom pager receives the full-width drags. Back in the details screen is ignored; the top-left arrow is the explicit exit.
- **Background listening** — [`BackgroundAudioService.java`](../wristtube-app/src/com/wristtube/app/BackgroundAudioService.java) is a low-importance foreground service with an ongoing MediaStyle notification and a MediaSession (media buttons and transport controls). The `MediaPlayer` itself lives in `MainActivity`; the service keeps the process alive while the UI is backgrounded or the screen is off and forwards notification/lock-screen actions back to the activity. AudioFocus is requested when playback starts and released on pause, completion, error or exit; the activity also listens for `ACTION_AUDIO_BECOMING_NOISY` to pause on headphone unplug.

<a id="build-from-source"></a>

### Build from source

**Requirements:** Windows 10/11, Python 3.8+, and internet access for the one-time toolchain download. No Android Studio or Gradle is needed.

1. **Google sign-in config (optional for building; works by default with the public proxy).**

   The checked-in `wristtube-app/assets/oauth_proxy.json` points at the WristTube OAuth proxy and lets a fresh source build support Google sign-in. To use **your own** OAuth client directly instead, create a Google Cloud project, enable **YouTube Data API v3**, configure the OAuth consent screen, and create a client ID of type **TVs and Limited Input devices**:

     ```powershell
     Copy-Item wristtube-app\assets\oauth_client.example.json wristtube-app\assets\oauth_client.json
     ```

     When `oauth_client.json` is present, direct mode takes priority over the public proxy. That file is git-ignored; never commit or share it — a built APK with direct mode embeds the same credentials.

2. **Set up the toolchain and build.**

   ```powershell
   python build-env\setup_env.py
   python build-env\build_apk.py
   ```

   `setup_env.py` downloads a JDK 17 and Android command-line tools, accepts SDK licenses, and installs Platform 34 and Build-Tools 34.0.0 under `build-env/`. `build_apk.py` compiles resources and Java, dexes, aligns, signs with a local debug key, and writes:

   ```text
   build-env\out\WristTube-v0.6.1-debug.apk
   ```

   The build works without any OAuth config (browsing and playback still work). With the checked-in `oauth_proxy.json`, a source build has Google sign-in via the public proxy; with your own `oauth_client.json`, it uses direct OAuth instead.

3. **Install on the watch over ADB.**

   ```powershell
   adb install -r build-env\out\WristTube-v0.6.1-debug.apk
   adb shell am start -n com.wristtube.app/.MainActivity
   ```

   Developer mode / USB debugging must be enabled on the watch. Link your own copy via `adb connect` (Wi-Fi debugging) or USB.

### Privacy and security

- **Scope:** only `https://www.googleapis.com/auth/youtube.readonly`. WristTube never sees your Google password and cannot subscribe, like, comment, upload, or modify your YouTube data.
- **Local data:** tokens, history, watch-later items, local likes, searches, playback positions and the last home/Popular feed metadata live in the app's private storage. Thumbnails are cached under the app's private cache directory (up to 24 MB) to speed up later launches. There is no first-party account system; the only project-run backend is the OAuth proxy described below.
- **OAuth proxy:** the Google Apps Script relay receives the device code, refresh token and a shared app key, performs the exchanges with Google using the server-side client secret, and returns Google's JSON response. It does not log or store tokens and does not receive your YouTube password or browsing history. Tokens transit through Google Apps Script infrastructure on their way to the app.
- **Network:** metadata and streams are fetched from Google APIs, `googlevideo`/`ytimg` hosts, and public Invidious instances. No analytics SDK, advertising network, or telemetry client is bundled.
- **Permissions:** `INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `FOREGROUND_SERVICE`, and `RECORD_AUDIO`. The microphone permission is requested only when you start voice search; keyboard search works without it. (Voice recognition did not return results on the test watch, so the keyboard is the reliable search path.)
- **Cleartext traffic:** the manifest allows cleartext HTTP because some fallback Invidious instances are HTTP-only. Prefer a trusted network if that matters to you.
- **OAuth pages:** [home](https://byliew07.github.io/wristtube-oauth/) · [privacy policy](https://byliew07.github.io/wristtube-oauth/privacy.html) · [terms of service](https://byliew07.github.io/wristtube-oauth/terms.html).

### Known limitations

- **OAuth app is in Production but unverified.** Google may show an “unverified app” warning on the consent screen, and the lifetime user cap is 100 until Google verification is complete; `youtube.readonly` is a sensitive scope, so verification is required to remove the cap/warning. If the project is switched back to Testing, only test users can sign in.
- **OAuth proxy dependency.** The public sign-in flow uses a Google Apps Script backend. If that backend is unavailable, sign-in and token refresh fail; browsing, search and playback via Invidious continue to work without an account. The shared app key in the APK is not confidential; it is only a basic gate for the proxy.
- **Read-only YouTube integration.** Like is stored only on the watch (it is not sent to YouTube and does not appear in the Liked list, which is read from YouTube when signed in); Watch Later is stored locally (not YouTube's Watch Later); Subscribe shows a “coming soon” toast; Download is a placeholder; and comments are read-only. Share opens Android's share sheet with a `youtu.be` link.
- **Public Invidious dependency.** Search, recommendations, streams and comments rely on volunteer-run instances. They may be slow, rate-limited, unavailable, or disappear; the app retries across a built-in list but cannot guarantee them.
- **Playback limits.** Progressive MP4 streams are used; the actual heights offered vary by video, and the player falls back to the closest available stream when the requested 240p/360p/480p is missing. Auto targets roughly 360p. Live streams and videos without a progressive stream do not play. A quality change applies to new playback, not the currently loaded stream. Audio mode reuses the full MP4, so it does not save bandwidth.
- **Background controls depend on the watch.** A MediaSession and MediaStyle notification provide previous / play-pause / next controls, but some watch firmware may hide lock-screen media controls or suppress ongoing notifications. Force-stopping the app or swiping it from recents still stops playback; pausing keeps the background notification alive only while background play is enabled.
- **Device-specific gesture fix.** Disabling `SwipeDismissLayout` by reflection depends on that framework class. If a firmware update removes or renames it, horizontal swipes may again be intercepted.
- **Black-screen recovery is best-effort.** Disabling the system swipe layout and adding a 4.5 s first-frame watchdog improved first-frame playback on the test watch, but the persistent black-screen case is not conclusively proven fixed. Reproducible reports with the video and steps are welcome.
- **Audio and media-control verification is still open.** Audio-mode previous/next and background listening have shipped since v0.5.2, and v0.6.0 adds AudioFocus handling plus MediaSession notification/lock-screen controls. On the test watch, system media keys (pause/play/next) worked, background audio stayed playing after pressing Home, and the public foreground notification was present; exhaustive checks on other watch firmware, wired headphone unplugging, and how each lockscreen renders media controls are still pending.
- **Interface language.** The app ships Simplified Chinese (default) and English, switchable in Settings. Video titles, channel names, comments and network error details remain in whatever language the source provides; English labels are longer and may be shortened or ellipsized on the 320×360 canvas.
- **Tested on one model so far.** Verified on a 小天才 Z8 (Android 8.1, 320×360, armeabi-v7a). The UI scales to the display, but other brands, aspect ratios and firmware are still untested; reports are welcome. The APK uses a debug signature.
- **Bundled font coverage and APK size.** Default mode uses Google Sans Flex for Latin and a bundled Noto Sans SC subset (GB2312 + common Traditional Chinese + UI punctuation) for CJK; rarer characters fall back to the watch font. System mode follows the watch for all non-icon text. The font subset is why the APK grew from about 2.6 MB to about 6.1 MB.
- **Comments are read-only and shallow.** Up to 12 top-level comments are shown; replies are not rendered, accounts/avatars can be missing, and only the first page of comments is loaded. A long comment shows six lines until tapped; tap again to collapse. If the video has comments turned off or the API reports them unavailable, the comments tab says so instead of offering a misleading retry.

### Roadmap

- [x] Scrollable, roomier channel page (v0.5.2, on-device verified)
- [x] Server-side OAuth proxy so the public APK can sign in without carrying the client secret (v0.5.3)
- [x] Neutral cover placeholders while real thumbnails load (v0.5.4)
- [x] Disk thumbnail cache, retryable thumbnail failures, bounded home/search network waits (v0.5.5)
- [x] Home/Popular feed cache, subscription and trending deadlines, working quality / Wi-Fi-only / local likes, AudioFocus and headphone-unplug pause, notification/lock-screen controls, 中文/English switch (v0.6.0)
- [x] Phone-style comments with tap-to-expand, complete-aspect overlay player with 5-second auto-hide, larger player controls, audio layout refresh, bundled Noto Sans SC and default/system font choice, dynamic settings cards (v0.6.1)
- [ ] Submit the OAuth app for Google verification (remove the unverified warning and raise the 100-user cap)
- [ ] Final on-device verification and fresh captures for audio previous/next and background listening
- [ ] Real subscribe/like write actions (requires broader OAuth scopes and a redesigned consent flow)
- [ ] Community testing on more Android 8.1 watch models, plus more languages beyond 中文/English

### Credits and license

- Fonts, icons, placeholder photography, screenshots and third-party services are credited in [`docs/CREDITS.md`](CREDITS.md). License texts are in [`docs/licenses/`](licenses/).
- WristTube is an independent hobby project and is **not affiliated with Google, YouTube or any watch manufacturer**.
- No open-source license has been chosen for the project code yet. It is published for viewing and reference; third-party components remain under their own licenses. © 2026 Bryan Liew.

<p align="right"><a href="#zh">跳到简体中文 ↓</a></p>

---

<a id="zh"></a>

## 简体中文

**腕上放映室（WristTube）** 是一款面向**安卓智能手表**的轻量全屏 YouTube 客户端，兼容 **Android 8.1（API 27）及以上**系统，无需 Google 移动服务（GMS）——让较老的安卓手表也能刷 YouTube。界面基于 320×360 虚拟画布绘制并随手表屏幕尺寸缩放；整个 App 用纯 Java 编写，所有界面都靠自定义 Canvas 绘制：不用 AndroidX、不用 Compose、不依赖 GMS。安装包约 **6.1 MB**，其中大部分是内置的 Noto Sans SC 中文字体子集。

> [!NOTE]
> **状态：个人自用 Beta，v0.6.1。** 面向 Android 8.1+ 安卓手表，在一台小天才 Z8（armeabi-v7a、320×360）上开发和测试；这是一个业余项目，不是官方 YouTube 客户端。

> [!IMPORTANT]
> **OAuth 客户端密钥只保存在服务端。** 公开版的 Google 登录通过一个小型 OAuth 代理（Google Apps Script）完成设备码和刷新令牌交换；客户端密钥只存在于这个私有后端，APK 和本仓库都不包含 Google OAuth 凭据。App 使用的代理地址 + 共享 app key 位于 `oauth_proxy.json`；共享 key 只是公开的应用标识，不是机密密钥。

**v0.6.1 新变化：** 更舒服的阅读和播放器。评论区改成手机风格的大字号单列排版；长评论默认最多 6 行，直接点评论即可展开全文，再点收起，不需要额外按钮。视频播放改为以整屏为舞台，但保持完整画面比例不裁切；顶部/底部控件叠加在视频上，尺寸更大，出现 5 秒后自动隐藏，轻点画面可再次显示或隐藏。音频页去掉顶部「正在收听」文字，封面、标题和作者整体上移并拉开标题与作者的间距。设置新增字体选项（默认内置 Google Sans Flex + Noto Sans SC，或跟随手表系统字体），卡片会根据副标题实际换行数自动变高。旧的进度条刻度已移除。Noto Sans SC 以 SIL Open Font License 随应用分发，详见致谢。

### 下载

[**前往 GitHub Releases 下载最新 APK →**](https://github.com/byliew07/WristTube/releases/latest)

- `WristTube-v0.6.1.apk` — 约 6.1 MB，debug 签名，minSdk 27（Android 8.1），无需 GMS。
- 下载后可直接通过腕上放映室 OAuth 代理登录 Google。**注意：** OAuth 应用已发布到 Production，但尚未通过 Google 验证；同意屏幕可能出现“未验证应用”提示，验证完成前全生命周期用户上限为 100 人。
- 通过 ADB 安装：`adb install -r WristTube-v0.6.1.apk`。不登录也能浏览、搜索、看推荐和播放。

### 一眼看懂

| | |
|:--|:--|
| **平台** | 安卓智能手表 · Android 8.1+（API 27+）· armeabi-v7a · 无需 GMS |
| **屏幕** | Canvas 界面以 320×360 为基准设计，并按手表实际屏幕缩放 |
| **测试机型** | 小天才 Z8 · Android 8.1 · 320×360 |
| **界面** | 100% 自定义 Canvas 绘制 · 深色主题 · 珊瑚橙强调色 |
| **技术栈** | Java 8 · 仅 Android Framework · 无 AndroidX / Compose / GMS |
| **包名** | `com.wristtube.app` · v0.6.1（versionCode 22）· debug 签名 |
| **Google 登录** | 设备码 OAuth + Apps Script 代理 · 客户端密钥保存在服务端 |
| **构建** | Python 调度 → `aapt2` + `javac` + `d8` + `apksigner` |

### 功能亮点

- ⌚ **为 Android 8.1+ 手表而生**——面向没有 GMS 的较老安卓智能手表，提供完整的 YouTube 客户端；Canvas 界面随屏幕缩放，不绑定某一个品牌或机型。
- 🔐 **没有 GMS 也能登录 Google**——标准 OAuth 2.0 设备码流程（「TV 和 limited input device」）。手表显示验证码，手机确认授权，App 获得 YouTube 订阅与喜欢的只读权限；令牌保存在本机并自动刷新。自 v0.5.3 起，设备码和刷新令牌交换走服务端代理，OAuth 客户端密钥不会打进 APK。
- ✨ **按你兴趣生成的首页**——用「喜欢」的视频和本机观看历史作种子，从 Invidious 拉取相关推荐，去重后最多 24 条大封面卡片。未登录且没有历史时回退到通用内容。
- 🧭 **像翻页一样顺手的三页详情**——频道、评论、接下来三页放在自定义 Pager 里：跟手 1:1、相邻页露出、边缘回弹、松手 220ms 吸附。通过反射禁用了手表系统的 `SwipeDismissLayout`，横向滑动完全交给 App。评论区用大字号单列排版；长评论点一下原地展开/收起；评论被关闭或不可用时直接说明，不会只显示笼统的加载失败。
- ▶️ **认真处理播放问题**——自动（约 360p）/ 240p / 360p / 480p 渐进式画质（按源实际可用流选最接近档位）、续播、自动连播、±10 秒、可拖动进度、缓冲转圈、直链探测；`googlevideo` 链接被拒时自动回退到 Invidious 本地代理。播放器以整屏为舞台但保持完整画面比例；控件叠加在视频上，尺寸放大，出现 5 秒后自动隐藏。
- 🖼️ **不拿无关图片冒充封面**——真实封面还在下载时，卡片显示中性占位图；真实封面到达后立即替换，不再在标题下方闪出别的视频/图库照片。
- ⚡ **封面和 feed 有缓存，等待有上限**——内存 + 磁盘缩略图缓存（上限 24MB）；失败的缩略图 60 秒后重试；上次成功的首页和热门 feed 会缓存到本地，下次启动秒开，刷新失败时离线也能保留上次内容；搜索总预算 22 秒、订阅流 15 秒、热门 20 秒，单个 Invidious 实例挂掉不会再让 App 卡上一分钟。
- 🎧 **带系统控制的音频收听模式**——独立的音频页：点封面放大、环形进度、队列上一首/下一首；前台服务负责后台收听，按 Home 或息屏后声音继续。封面、标题与作者整体上移，作者与播放按钮之间留出明显空隙。MediaSession + MediaStyle 通知在通知栏/锁屏提供上一首、播放/暂停、下一首；播放前申请 AudioFocus，耳机拔出或其他应用抢占声音时暂停，短暂失焦结束后恢复。
- ⚙️ **真正生效的设置**——全屏大字的画质选择页（自动约 360p / 240p / 360p / 480p），对新播放生效；可选的「仅 Wi-Fi 播放」会阻止移动网络下开始播放；自动连播可开关；字体可在默认（内置 Google Sans Flex + Noto Sans SC）和手表系统字体之间切换；界面可立即在 中文 / English 之间切换。每张设置卡片会按副标题实际行数自动变高。
- 👍 **会持久保存的本机喜欢**——在详情页点「喜欢」会保存在手表上，回到该视频时恢复状态；目前不会写入 YouTube，也不会出现在从 YouTube 读取的「喜欢」列表里。
- 📱 **为手指重新设计的频道页**——v0.5.2 把频道页改成可上下滚动：108px 大圆头像、19px 频道名、四个 60px 高的大胶囊，间距更充裕。
- 🗂️ **紧凑的资料库**——搜索、订阅、历史、本机稍后看、喜欢的视频统一使用大封面卡片；历史记录续播进度，下次接着看。
- 🪶 **依赖少，字体占了大头**——没有 AndroidX、Compose、图片加载库、统计 SDK 或内置运行时；安装包约 6.1 MB，其中主要是内置的 Noto Sans SC 子集，其余是代码、Google Sans Flex、图标和少量占位照片。

### 截图

以下都是英文界面在小天才 Z8 真机 320×360 上的真实截图。v0.6.1 有改动的界面（首页、视频播放、音频、评论、设置）为重新截取；其余界面沿用同一台手表在 v0.6.0 的截图，布局没有变化。点开总览可看大图。

<p align="center">
  <a href="screenshots/contact-sheet.png"><img src="screenshots/contact-sheet.png" alt="腕上放映室英文界面截图画廊：首页、热门、浏览、搜索结果、视频播放、音频模式、频道页、频道操作、评论、接下来、订阅、历史、喜欢、设置、视频画质、播放选项、全屏播放、展开的评论、展开的音频封面和字体选项" width="100%"></a>
</p>

频道页，顶部与下滑后：

| 频道页 · 顶部 | 频道页 · 下滑后 |
|:--:|:--:|
| <img src="screenshots/07-channel.png" width="300" alt="频道页顶部：大圆头像、频道名、订阅人数与订阅按钮，以及喜欢、稍后看胶囊"> | <img src="screenshots/08-channel-actions.png" width="300" alt="频道页向下滑动后：稍后看、下载和分享胶囊"> |
| 左侧 108px 大头像；右侧依次是频道名、订阅人数和订阅按钮。 | 向下滑看到稍后看、下载、分享；顶部标题栏和页码圆点保持固定。 |

### 实现细节

```mermaid
flowchart LR
    WATCH["安卓智能手表<br/>Android 8.1+ · 无需 GMS"] --> UI["WatchView<br/>自定义 Canvas 界面"]
    UI --> MAIN["MainActivity<br/>生命周期 · 播放器 · Pager"]
    MAIN --> AUTH["GoogleAuth<br/>设备码流程"]
    AUTH --> PROXY["Apps Script OAuth 代理<br/>客户端密钥在服务端"]
    PROXY --> GOOGLE["Google OAuth<br/>设备码 / 令牌端点"]
    AUTH --> YT["YouTube Data API v3<br/>只读"]
    MAIN --> INV["Invidious 实例<br/>搜索 · 元数据 · 流"]
    INV --> MEDIA["VideoView / MediaPlayer"]
    MAIN --> MEDIA
    MAIN --> BG["BackgroundAudioService<br/>前台服务"]
```

- **界面**——[`WatchView.java`](../wristtube-app/src/com/wristtube/app/WatchView.java) 负责全部屏幕：布局、点击区域、惯性滚动、三页 Pager 和所有 Canvas 绘制；没有 XML 布局。界面文案在绘制时通过 [`I18n.java`](../wristtube-app/src/com/wristtube/app/I18n.java) 选择，所以切换语言立即生效。
- **播放**——[`MainActivity.java`](../wristtube-app/src/com/wristtube/app/MainActivity.java) 协调 `VideoView`/`MediaPlayer`、音频队列与前进/后退栈、进度保存、前台服务和错误恢复。如果声音已经在播放，但 4.5 秒后还没有首帧渲染，看门狗会在当前位置重建一次播放器。
- **数据**——[`Backend.java`](../wristtube-app/src/com/wristtube/app/Backend.java) 通过一组带故障回退的公共 Invidious 实例获取搜索、推荐、评论、频道数据和音视频流。直链 `googlevideo` 会先探测；失败后改走实例的本地代理。
- **登录**——[`GoogleAuth.java`](../wristtube-app/src/com/wristtube/app/GoogleAuth.java) 实现设备码授权、令牌刷新、撤销和只读 YouTube Data API 调用。存在 `assets/oauth_client.json` 时直接访问 Google（方便本地构建）；否则使用 `assets/oauth_proxy.json`，向代理发送 JSON 动作（`start`、`poll`、`refresh`、`revoke`）。
- **OAuth 代理**——一个私有的 Google Apps Script Web App 持有 client id/secret，校验共享 app key，转发 Google 的设备码/令牌响应，不记录、不存储令牌。公开仓库只包含代理地址 + 共享 key；客户端密钥只存在于 Apps Script 项目里。服务端源码：[`backend/apps-script/Code.gs`](../backend/apps-script/Code.gs) · 部署说明：[`backend/README.md`](../backend/README.md)。
- **本地保存**——[`Prefs.java`](../wristtube-app/src/com/wristtube/app/Prefs.java) 用 App 私有的 `SharedPreferences` 保存历史、稍后看、持久化的本机喜欢、最近搜索、设置、播放位置、首页/热门 feed 缓存（各最多 32 条）和 OAuth 令牌。feed 缓存只含卡片元数据，不含令牌或流地址，退出登录时会清空。
- **左滑退出之谜**——手表框架把 `android.R.id.content` 换成了 `com.android.internal.widget.SwipeDismissLayout`；它会在 `onBackPressed` 之前拦截横滑并结束 Activity。`MainActivity.disableSystemSwipeDismiss()` 找到该视图并反射调用 `setDismissable(false)`，此后全宽横滑都交给自定义 Pager。详情页里系统返回键会被忽略，左上角箭头才是明确出口。
- **后台收听**——[`BackgroundAudioService.java`](../wristtube-app/src/com/wristtube/app/BackgroundAudioService.java) 是一个低优先级、带常驻 MediaStyle 通知和 MediaSession（媒体按键与播放控制）的前台服务。`MediaPlayer` 本体仍由 `MainActivity` 持有；服务负责在界面退到后台或息屏时保活进程，并把通知栏/锁屏操作转回 Activity。播放开始时申请 AudioFocus，在暂停、播放完成、出错或退出时释放；Activity 还监听 `ACTION_AUDIO_BECOMING_NOISY`，在耳机拔出时自动暂停。

<a id="build-zh"></a>

### 从源码构建

**环境要求：** Windows 10/11、Python 3.8+；首次运行工具链脚本需要联网。不需要 Android Studio 或 Gradle。

1. **Google 登录配置（构建可不填；默认即可使用公开代理）。**

   仓库里的 `wristtube-app/assets/oauth_proxy.json` 指向 WristTube 公开 OAuth 代理，因此源码直接构建默认就能使用 Google 登录。若要改用**你自己的** OAuth 客户端直连，请在 Google Cloud 新建项目、启用 **YouTube Data API v3**、配置 OAuth 同意屏幕，并新建 **TVs and Limited Input devices** 类型的客户端 ID：

     ```powershell
     Copy-Item wristtube-app\assets\oauth_client.example.json wristtube-app\assets\oauth_client.json
     ```

     存在 `oauth_client.json` 时，直连模式优先于公开代理。该文件已被 `.gitignore` 忽略，请不要提交或分享它——以直连模式构建的 APK 会内嵌同样的凭据。

2. **准备工具链并构建。**

   ```powershell
   python build-env\setup_env.py
   python build-env\build_apk.py
   ```

   `setup_env.py` 会下载 JDK 17 与 Android 命令行工具，接受 SDK 许可，并在 `build-env/` 下安装 Platform 34 和 Build-Tools 34.0.0。`build_apk.py` 负责资源编译、Java 编译、dex、对齐、用本地 debug 密钥签名，最终输出：

   ```text
   build-env\out\WristTube-v0.6.1-debug.apk
   ```

   完全没有任何 OAuth 配置也能构建（浏览、播放仍可用）。有仓库自带的 `oauth_proxy.json` 时，源码构建可通过公开代理登录；放入自己的 `oauth_client.json` 后则改为直连 OAuth。

3. **通过 ADB 安装到手表。**

   ```powershell
   adb install -r build-env\out\WristTube-v0.6.1-debug.apk
   adb shell am start -n com.wristtube.app/.MainActivity
   ```

   手表需开启开发者模式 / USB 调试。请用 `adb connect`（Wi-Fi 调试）或 USB 连接你自己的设备。

### 隐私与安全

- **权限范围：** 仅 `https://www.googleapis.com/auth/youtube.readonly`。腕上放映室看不到你的 Google 密码，也不能订阅、点赞、评论、上传或修改你的 YouTube 数据。
- **本机数据：** 令牌、历史、稍后看、本机喜欢、搜索记录、播放位置和上次首页/热门 feed 的元数据都保存在 App 私有存储中；缩略图会缓存在 App 私有缓存目录（最多 24MB）以加快下次启动。没有自建账号系统，唯一的项目自营后端是下述 OAuth 代理。
- **OAuth 代理：** Google Apps Script 中转服务接收设备码、refresh token 和共享 app key，使用服务端保存的 client secret 向 Google 换取令牌，并把 Google 的 JSON 响应返回给 App。代理不记录、不存储令牌，也不会收到你的 YouTube 密码或浏览历史；令牌在往返 App 的途中会经过 Google Apps Script 基础设施。
- **网络：** 元数据和流来自 Google API、`googlevideo`/`ytimg` 主机以及公共 Invidious 实例；未内置统计 SDK、广告网络或遥测客户端。
- **权限：** `INTERNET`、`ACCESS_NETWORK_STATE`、`WAKE_LOCK`、`FOREGROUND_SERVICE`、`RECORD_AUDIO`。麦克风权限只在你启动语音搜索时申请；键盘搜索不需要它。（测试手表上的系统语音识别没有返回结果，实际可靠的是键盘搜索。）
- **明文流量：** Manifest 允许明文 HTTP，因为部分回退 Invidious 实例只有 HTTP。如果你介意，请只在可信网络下使用。
- **OAuth 页面：** [主页](https://byliew07.github.io/wristtube-oauth/) · [隐私政策](https://byliew07.github.io/wristtube-oauth/privacy.html) · [服务条款](https://byliew07.github.io/wristtube-oauth/terms.html)。

### 已知限制

- **OAuth 已发布到 Production，但尚未通过 Google 验证。** Google 同意屏幕可能出现“未验证应用”提示；验证完成前，全生命周期用户上限为 100 人。`youtube.readonly` 属于敏感权限，要通过 Google 验证后才能取消上限/提示。如果项目切回 Testing，则只有测试名单账号能登录。
- **依赖 OAuth 代理。** 公开版的登录使用 Google Apps Script 后端；如果该后端不可用，登录和令牌刷新会失败，但基于 Invidious 的浏览、搜索和播放在不登录时仍可用。APK 里的共享 app key 不是机密，只是代理的一道基础门槛。
- **YouTube 集成是只读的。** 「喜欢」只保存在手表本机（不会写入 YouTube，也不会出现在登录后从 YouTube 读取的「喜欢」列表里）；「稍后看」存在本机（不是 YouTube 的稍后看）；「订阅」提示后续开放；「下载」是占位功能；评论只读；「分享」会调起 Android 分享面板并附带 `youtu.be` 链接。
- **依赖公共 Invidious。** 搜索、推荐、流和评论都依赖志愿者运行的实例，可能很慢、被限流、不可用或消失；App 会在内置列表里重试，但无法保证可用。
- **播放限制。** 使用渐进式 MP4 流；每支视频实际提供的清晰度不同，请求的 240p/360p/480p 不存在时会退到最接近的可用档位；「自动」约目标 360p。直播和没有渐进流的视频无法播放。修改画质只对之后的新播放生效，不会切换正在播放的流。音频模式直接复用整段 MP4，因此并不省流量。
- **后台控制取决于手表固件。** 已通过 MediaSession 和 MediaStyle 通知提供上一首、播放/暂停、下一首控制，但部分手表固件可能隐藏锁屏媒体控制或不显示常驻通知。从多任务划掉或强杀仍会停止播放；暂停后通知会保留，但仅当开启后台收听时才会保留后台服务。
- **设备专属手势修复。** 反射禁用 `SwipeDismissLayout` 依赖手表的框架类；如果固件更新后类不存在或改名，横滑可能又会触发系统退出。
- **黑屏恢复是尽力而为。** 禁用系统滑动布局加上 4.5 秒首帧看门狗，改善了测试设备的起播表现，但持续黑屏是否彻底解决还缺少充分验证。欢迎提供可复现的视频和操作步骤。
- **音频与媒体控制的复验还不完整。** 音频页上一首/下一首和后台收听自 v0.5.2 已实现，v0.6.0 又加入了 AudioFocus 处理和 MediaSession 通知栏/锁屏控制。在测试手表上，系统媒体键（暂停/播放/下一首）有效，按 Home 后后台音频继续播放，公开的前台通知也已确认存在；但其他手表固件的适配、有线耳机拔出硬件测试，以及各固件锁屏媒体控制的显示样式仍待全面验证。
- **界面语言。** App 内置简体中文（默认）和英文，可在设置中切换；视频标题、频道名、评论和网络错误详情仍保持数据源提供的语言；英文标签更长，在 320×360 画布上可能被缩短或省略。
- **目前只在一台机型上验证。** 已在小天才 Z8（Android 8.1、320×360、armeabi-v7a）上实测；界面会随屏幕缩放，但其他品牌、屏幕比例和固件仍未验证，欢迎反馈。APK 使用 debug 签名。
- **内置字体覆盖与体积。** 默认模式拉丁字符使用 Google Sans Flex，中文使用内置 Noto Sans SC 子集（GB2312 + 常用繁体字 + 界面标点）；子集之外的生僻字会回退到手表系统字体。系统模式会让所有非图标文本跟随手表。字体子集使安装包从约 2.6 MB 增加到约 6.1 MB。
- **评论是只读且有限的。** 最多显示前 12 条一级评论，不显示回复；头像/账号可能缺失；只加载第一页评论。长评论默认显示 6 行，点一下展开，再点收起。如果视频关闭了评论或 API 报告评论不可用，评论区会直接说明，而不是只给一个笼统的重试错误。

### 路线图

- [x] 可上下滚动、更宽松的频道页（v0.5.2，真机验证）
- [x] 服务端 OAuth 代理，让公开 APK 无需携带客户端密钥即可登录（v0.5.3）
- [x] 真实封面加载前使用中性占位图，不再显示无关图片（v0.5.4）
- [x] 磁盘缩略图缓存、失败封面重试、首页/搜索网络总超时（v0.5.5）
- [x] 首页/热门 feed 缓存、订阅/热门总超时、画质/仅 Wi-Fi/本机喜欢生效、AudioFocus 与耳机拔出暂停、通知栏/锁屏控制、中文/英文切换（v0.6.0）
- [x] 手机风格评论区与点击展开、完整比例全屏播放器与 5 秒自动隐藏、放大的播放控件、音频页布局调整、内置 Noto Sans SC 与默认/系统字体选项、动态设置卡片（v0.6.1）
- [ ] 提交 Google OAuth 应用验证（去掉未验证提示并提升 100 用户上限）
- [ ] 音频上一首/下一首和后台收听的最终真机复验与新版截图
- [ ] 真正的订阅/点赞写入（需要更广的 OAuth 权限并重新设计授权流程）
- [ ] 更多 Android 8.1 手表的社区测试，以及中英文之外的语言

### 致谢与许可

- 字体、图标、占位图片、截图和第三方服务见 [`docs/CREDITS.md`](CREDITS.md)；许可证全文见 [`docs/licenses/`](licenses/)。
- 腕上放映室是独立的业余项目，**与 Google、YouTube 或任何手表厂商没有关联**，也未获得其背书。
- 项目代码暂未选择开源许可证，公开仅供查看与参考；第三方组件仍分别适用其自身许可证。© 2026 Bryan Liew。

<p align="right"><a href="#english">back to top · 回到英文 ↑</a></p>
