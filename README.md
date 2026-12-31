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
  <img alt="APK ~2.6 MB" src="https://img.shields.io/badge/APK-~2.6%20MB-FF6B4A?style=flat-square">
  <img alt="Version v0.5.2" src="https://img.shields.io/badge/version-v0.5.2-FF6B4A?style=flat-square">
  <img alt="Personal beta" src="https://img.shields.io/badge/status-personal%20beta-6B7280?style=flat-square">
</p>

<p align="center">
  <img src="docs/assets/banner.png" alt="WristTube — a lightweight YouTube client for Android smartwatches running Android 8.1+" width="100%">
</p>

<a id="english"></a>

## English

**WristTube** is a lightweight, full-screen YouTube client for **Android smartwatches**. It is built to run on **Android 8.1 (API 27) and newer** without Google Mobile Services — including older watches that official YouTube no longer supports. The UI is drawn on a 320×360 virtual Canvas and scaled to the watch's display, and the app is pure Java: no AndroidX, no Compose, no GMS. The result is a ~2.6 MB APK designed to feel at home on a tiny wrist screen.

> [!NOTE]
> **Status — personal beta, v0.5.2.** Built for Android 8.1+ smartwatches; developed and tested on a 小天才 Z8 (armeabi-v7a, 320×360). This is a hobby project, not an official YouTube client.

> [!IMPORTANT]
> **No OAuth client secret is published here.** The public release APK is built without the author's Google OAuth credentials, so Google sign-in is disabled in that build; browsing, search, recommendations and playback still work. To enable Google sign-in, follow [Build from source](#build-from-source) with your own OAuth client. The public source mirrors v0.5.2 with one personal email address removed from an error message.

### Download

[**Download the latest APK from GitHub Releases →**](https://github.com/byliew07/WristTube/releases/latest)

- `WristTube-v0.5.2.apk` — ~2.6 MB, debug-signed, minSdk 27 (Android 8.1), no GMS required.
- The public build has **no OAuth credentials**, so Google sign-in is disabled. Invidious-powered browsing, search, recommendations and playback work; subscriptions and liked videos need your own OAuth client and a source build.
- Install with ADB: `adb install -r WristTube-v0.5.2.apk`.

### At a glance

| | |
|:--|:--|
| **Platform** | Android smartwatches · Android 8.1+ (API 27+) · armeabi-v7a · no GMS |
| **Display** | Canvas UI designed on a 320×360 base and scaled to the watch's screen |
| **Tested on** | 小天才 Z8 · Android 8.1 · 320×360 |
| **UI** | 100% custom Canvas drawing · dark theme · coral accent |
| **Stack** | Java 8 · Android framework only · no AndroidX / Compose / GMS |
| **Package** | `com.wristtube.app` · v0.5.2 (versionCode 17) · debug-signed |
| **Build** | Python orchestrator → `aapt2` + `javac` + `d8` + `apksigner` |

### Highlights

- ⌚ **Made for Android 8.1+ watches** — a full YouTube client for older Android smartwatches without GMS. The Canvas UI scales to the watch screen, so it is not tied to one brand or model.
- 🔐 **Google sign-in without GMS** — standard OAuth 2.0 device-code flow (“TVs and Limited Input devices”). The app shows a code, you approve it on your phone, and it receives read-only access to your YouTube subscriptions and liked videos. Tokens stay on the watch and refresh automatically.
- ✨ **A home feed built from your interests** — seeds are taken from your liked videos and local watch history; related videos are fetched from Invidious, deduplicated, and shown as a feed of up to 24 large-cover cards. Logged-out first launch falls back to generic content.
- 🧭 **Details that swipe like pages** — Channel, Comments and Up Next live in a custom pager with 1:1 finger tracking, peeking neighbour pages, rubber-band edges and a 220 ms settle. The watch's system `SwipeDismissLayout` is disabled reflectively so horizontal drags belong to the app.
- ▶️ **Video playback that copes with real life** — 360p progressive streams, resume positions, auto-play, ±10 s seeking, draggable progress, a buffering spinner, direct-stream probing, and automatic fallback to a local Invidious proxy when a `googlevideo` URL is rejected.
- 🎧 **Listening mode** — a dedicated audio page with an expandable cover, a ring progress indicator, a queue with previous/next history, and a foreground-service background mode that keeps audio playing when you press Home or turn the screen off.
- 📱 **Channel page made for thumbs** — v0.5.2 turns the channel tab into a vertically scrollable page: a 108 px avatar, 19 px channel name, and four 60 px-tall action capsules with generous spacing.
- 🗂️ **A compact library** — search, subscriptions, history, local watch later, and liked videos all use the same big-cover card language. History tracks progress so you can continue where you stopped.
- 🪶 **Small by design** — no AndroidX, Compose, image-loading library, analytics SDK or bundled runtime; assets are a few fonts, icons and placeholder photos. The debug APK is about 2.6 MB.

### Screenshots

All images below are real captures from a physical 小天才 Z8 at 320×360. Click the gallery to open it at full size.

<p align="center">
  <a href="docs/screenshots/contact-sheet.png"><img src="docs/screenshots/contact-sheet.png" alt="WristTube gallery: home, for you, channel page, video player, music video, up next, subscriptions, search, history, liked and sign-in" width="100%"></a>
</p>

The v0.5.2 channel page, top and scrolled:

| Channel page — top | Channel page — scrolled |
|:--:|:--:|
| <img src="docs/screenshots/03-channel.png" width="300" alt="Channel page top: large avatar, name, subscriber count and subscribe button; first two action capsules visible"> | <img src="docs/screenshots/04-channel-scrolled.png" width="300" alt="Channel page after scrolling: watch later, download and share capsules"> |
| 108 px avatar on the left; name, subscriber count and subscribe button on the right. | Scroll down for Watch Later, Download and Share; the top bar and pager dots stay fixed. |

### Under the hood

```mermaid
flowchart LR
    WATCH["Android smartwatch<br/>Android 8.1+ · no GMS"] --> UI["WatchView<br/>custom Canvas UI"]
    UI --> MAIN["MainActivity<br/>lifecycle · players · pager"]
    MAIN --> AUTH["GoogleAuth<br/>device-code OAuth"]
    AUTH --> YT["YouTube Data API v3<br/>read-only"]
    MAIN --> INV["Invidious instances<br/>search · metadata · streams"]
    INV --> MEDIA["VideoView / MediaPlayer"]
    MAIN --> MEDIA
    MAIN --> BG["BackgroundAudioService<br/>foreground service"]
```

- **UI** — [`WatchView.java`](wristtube-app/src/com/wristtube/app/WatchView.java) owns every screen: layout, hit testing, momentum scrolling, the three-page pager, and all Canvas drawing. There are no XML layouts.
- **Playback** — [`MainActivity.java`](wristtube-app/src/com/wristtube/app/MainActivity.java) coordinates `VideoView`/`MediaPlayer`, the audio queue and back/forward stacks, progress persistence, the foreground service, and error recovery. If audio is playing but the first video frame has not rendered after 4.5 s, a watchdog rebuilds the player once at the current position.
- **Data** — [`Backend.java`](wristtube-app/src/com/wristtube/app/Backend.java) talks to a list of public Invidious instances with fallbacks for search, recommendations, comments, channel data and streams. Direct `googlevideo` URLs are probed first; a failing URL moves to the local proxy path of an instance.
- **Auth** — [`GoogleAuth.java`](wristtube-app/src/com/wristtube/app/GoogleAuth.java) implements the device authorization grant, token refresh, revocation, and read-only YouTube Data API calls.
- **Persistence** — [`Prefs.java`](wristtube-app/src/com/wristtube/app/Prefs.java) stores history, local watch later, recent searches, settings, playback positions and OAuth tokens in app-private `SharedPreferences`.
- **The swipe mystery** — the watch framework replaces `android.R.id.content` with `com.android.internal.widget.SwipeDismissLayout`, which intercepts horizontal swipes and finishes the activity before `onBackPressed` can help. `MainActivity.disableSystemSwipeDismiss()` finds that view and calls `setDismissable(false)` through reflection; after that, the custom pager receives the full-width drags. Back in the details screen is ignored; the top-left arrow is the explicit exit.
- **Background listening** — [`BackgroundAudioService.java`](wristtube-app/src/com/wristtube/app/BackgroundAudioService.java) is a low-importance foreground service with an ongoing notification. The `MediaPlayer` itself lives in `MainActivity`; the service keeps the process alive while the UI is backgrounded or the screen is off.

<a id="build-from-source"></a>

### Build from source

**Requirements:** Windows 10/11, Python 3.8+, and internet access for the one-time toolchain download. No Android Studio or Gradle is needed.

1. **Configure your own Google OAuth client (optional for building, required for sign-in).**
   - Create a Google Cloud project and enable **YouTube Data API v3**.
   - Configure the OAuth consent screen. While the app is in **Testing**, add your Google account under **Test users**.
   - Create an OAuth client ID of the type **TVs and Limited Input devices**.
   - Copy the example and fill in the values:

     ```powershell
     Copy-Item wristtube-app\assets\oauth_client.example.json wristtube-app\assets\oauth_client.json
     ```

     The real `oauth_client.json` files are git-ignored. Never commit or share them — a built APK contains the same credentials.

2. **Set up the toolchain and build.**

   ```powershell
   python build-env\setup_env.py
   python build-env\build_apk.py
   ```

   `setup_env.py` downloads a JDK 17 and Android command-line tools, accepts SDK licenses, and installs Platform 34 and Build-Tools 34.0.0 under `build-env/`. `build_apk.py` compiles resources and Java, dexes, aligns, signs with a local debug key, and writes:

   ```text
   build-env\out\WristTube-v0.5.2-debug.apk
   ```

   The build works without an `oauth_client.json`, but Google sign-in will be unavailable until you add one.

3. **Install on the watch over ADB.**

   ```powershell
   adb install -r build-env\out\WristTube-v0.5.2-debug.apk
   adb shell am start -n com.wristtube.app/.MainActivity
   ```

   Developer mode / USB debugging must be enabled on the watch. Link your own copy via `adb connect` (Wi-Fi debugging) or USB.

### Privacy and security

- **Scope:** only `https://www.googleapis.com/auth/youtube.readonly`. WristTube never sees your Google password and cannot subscribe, like, comment, upload, or modify your YouTube data.
- **Local data:** tokens, history, watch-later items, searches and playback positions live in the app's private storage. There is no first-party account system or project-run backend.
- **Network:** metadata and streams are fetched from Google APIs, `googlevideo`/`ytimg` hosts, and public Invidious instances. No analytics SDK, advertising network, or telemetry client is bundled.
- **Permissions:** `INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `FOREGROUND_SERVICE`, and `RECORD_AUDIO`. The microphone permission is requested only when you start voice search; keyboard search works without it. (Voice recognition did not return results on the test watch, so the keyboard is the reliable search path.)
- **Cleartext traffic:** the manifest allows cleartext HTTP because some fallback Invidious instances are HTTP-only. Prefer a trusted network if that matters to you.
- **OAuth pages:** [home](https://byliew07.github.io/wristtube-oauth/) · [privacy policy](https://byliew07.github.io/wristtube-oauth/privacy.html) · [terms of service](https://byliew07.github.io/wristtube-oauth/terms.html).

### Known limitations

- **OAuth is in Testing mode.** In the original setup only explicitly added test accounts can sign in, and refresh tokens expire after about 7 days. For a fresh build, use your own OAuth client; publish the app to Production if you need other accounts.
- **Read-only YouTube integration.** Like toggles only the local button state in this build, Watch Later is stored locally (not YouTube's Watch Later), Subscribe shows a “coming soon” toast, Download is a placeholder, and comments are read-only. Share opens Android's share sheet with a `youtu.be` link.
- **Public Invidious dependency.** Search, recommendations, streams and comments rely on volunteer-run instances. They may be slow, rate-limited, unavailable, or disappear; the app retries across a built-in list but cannot guarantee them.
- **Playback limits.** Progressive MP4 streams are capped around 360p; live streams and videos without a progressive stream do not play. The quality setting is a preference only. Audio mode reuses the full MP4, so it does not save bandwidth.
- **Background listening is minimal.** There is no `MediaSession`, lock-screen UI or notification transport controls. Force-stopping the app or swiping it from recents stops playback, and some watch firmware may suppress the notification.
- **Device-specific gesture fix.** Disabling `SwipeDismissLayout` by reflection depends on that framework class. If a firmware update removes or renames it, horizontal swipes may again be intercepted.
- **Black-screen recovery is best-effort.** Disabling the system swipe layout and adding a 4.5 s first-frame watchdog improved first-frame playback on the test watch, but the persistent black-screen case is not conclusively proven fixed. Reproducible reports with the video and steps are welcome.
- **Audio verification is still open.** Audio-mode previous/next and background listening are implemented and included in v0.5.2, but a dedicated final on-device verification and fresh screenshots of those two features were not completed. The gallery intentionally omits the older audio-page screenshots.
- **UI language.** The in-app interface is currently Chinese only; this README is bilingual. UI localization is not implemented yet.
- **Tested on one model so far.** Verified on a 小天才 Z8 (Android 8.1, 320×360, armeabi-v7a). The UI scales to the display, but other brands, aspect ratios and firmware are still untested; reports are welcome. The APK uses a debug signature.

### Roadmap

- [x] Scrollable, roomier channel page (v0.5.2, on-device verified)
- [ ] Final on-device verification and fresh captures for audio previous/next and background listening
- [ ] Optional MediaSession / notification playback controls
- [ ] Real subscribe/like write actions (requires broader OAuth scopes and a redesigned consent flow)
- [ ] English UI and community testing on more Android 8.1 watch models

### Credits and license

- Fonts, icons, placeholder photography, screenshots and third-party services are credited in [`docs/CREDITS.md`](docs/CREDITS.md). License texts are in [`docs/licenses/`](docs/licenses/).
- WristTube is an independent hobby project and is **not affiliated with Google, YouTube or any watch manufacturer**.
- No open-source license has been chosen for the project code yet. It is published for viewing and reference; third-party components remain under their own licenses. © 2026 Bryan Liew.

<p align="right"><a href="#zh">跳到简体中文 ↓</a></p>

---

<a id="zh"></a>

## 简体中文

**腕上放映室（WristTube）** 是一款面向**安卓智能手表**的轻量全屏 YouTube 客户端，兼容 **Android 8.1（API 27）及以上**系统，无需 Google 移动服务（GMS）——让较老的安卓手表也能刷 YouTube。界面基于 320×360 虚拟画布绘制并随手表屏幕尺寸缩放；整个 App 用纯 Java 编写，所有界面都靠自定义 Canvas 绘制：不用 AndroidX、不用 Compose、不依赖 GMS。最终安装包约 **2.6 MB**，希望在小手腕上也能顺手好看。

> [!NOTE]
> **状态：个人自用 Beta，v0.5.2。** 面向 Android 8.1+ 安卓手表，在一台小天才 Z8（armeabi-v7a、320×360）上开发和测试；这是一个业余项目，不是官方 YouTube 客户端。

> [!IMPORTANT]
> **仓库里没有放 OAuth 客户端密钥。** 公开 Release 里的 APK 不含作者自己的 Google OAuth 凭据，因此该构建无法使用 Google 登录；浏览、搜索、推荐和播放仍然可用。需要 Google 登录请按[从源码构建](#build-zh)换成你自己的 OAuth 客户端后重新构建。公开源码对应 v0.5.2，仅删去了一条报错文案里的个人邮箱地址。

### 下载

[**前往 GitHub Releases 下载最新 APK →**](https://github.com/byliew07/WristTube/releases/latest)

- `WristTube-v0.5.2.apk` — 约 2.6 MB，debug 签名，minSdk 27（Android 8.1），无需 GMS。
- 公开构建**不含 OAuth 凭据**，因此 Google 登录不可用；基于 Invidious 的浏览、搜索、推荐和播放仍可使用。订阅与喜欢的视频需要换成你自己的 OAuth 客户端后从源码构建。
- 通过 ADB 安装：`adb install -r WristTube-v0.5.2.apk`。

### 一眼看懂

| | |
|:--|:--|
| **平台** | 安卓智能手表 · Android 8.1+（API 27+）· armeabi-v7a · 无需 GMS |
| **屏幕** | Canvas 界面以 320×360 为基准设计，并按手表实际屏幕缩放 |
| **测试机型** | 小天才 Z8 · Android 8.1 · 320×360 |
| **界面** | 100% 自定义 Canvas 绘制 · 深色主题 · 珊瑚橙强调色 |
| **技术栈** | Java 8 · 仅 Android Framework · 无 AndroidX / Compose / GMS |
| **包名** | `com.wristtube.app` · v0.5.2（versionCode 17）· debug 签名 |
| **构建** | Python 调度 → `aapt2` + `javac` + `d8` + `apksigner` |

### 功能亮点

- ⌚ **为 Android 8.1+ 手表而生**——面向没有 GMS 的较老安卓智能手表，提供完整的 YouTube 客户端；Canvas 界面随屏幕缩放，不绑定某一个品牌或机型。
- 🔐 **没有 GMS 也能登录 Google**——标准 OAuth 2.0 设备码流程（「TV 和 limited input device」）。手表显示验证码，手机确认授权，App 获得 YouTube 订阅与喜欢的只读权限；令牌保存在本机并自动刷新。
- ✨ **按你兴趣生成的首页**——用「喜欢」的视频和本机观看历史作种子，从 Invidious 拉取相关推荐，去重后最多 24 条大封面卡片。未登录且没有历史时回退到通用内容。
- 🧭 **像翻页一样顺手的三页详情**——频道、评论、接下来三页放在自定义 Pager 里：跟手 1:1、相邻页露出、边缘回弹、松手 220ms 吸附。通过反射禁用了手表系统的 `SwipeDismissLayout`，横向滑动完全交给 App。
- ▶️ **认真处理播放问题**——360p 渐进式 MP4、续播、自动连播、±10 秒、可拖动进度、缓冲转圈、直链探测；`googlevideo` 链接被拒时自动回退到 Invidious 本地代理。
- 🎧 **音频收听模式**——独立的音频页：点封面放大、环形进度、队列上一首/下一首；前台服务负责后台收听，按 Home 或息屏后声音继续。
- 📱 **为手指重新设计的频道页**——v0.5.2 把频道页改成可上下滚动：108px 大圆头像、19px 频道名、四个 60px 高的大胶囊，间距更充裕。
- 🗂️ **紧凑的资料库**——搜索、订阅、历史、本机稍后看、喜欢的视频统一使用大封面卡片；历史记录续播进度，下次接着看。
- 🪶 **小是设计的一部分**——没有 AndroidX、Compose、图片加载库、统计 SDK 或内置运行时；资源只有少量字体、图标和占位照片，debug APK 约 2.6 MB。

### 截图

以下都是小天才 Z8 真机 320×360 截图，点开总览可看大图。

<p align="center">
  <a href="docs/screenshots/contact-sheet.png"><img src="docs/screenshots/contact-sheet.png" alt="腕上放映室截图画廊：首页、账号推荐、频道页、视频播放、音乐视频、接下来、订阅、搜索、历史、喜欢和 Google 登录" width="100%"></a>
</p>

v0.5.2 的频道页，顶部与下滑后：

| 频道页 · 顶部 | 频道页 · 下滑后 |
|:--:|:--:|
| <img src="docs/screenshots/03-channel.png" width="300" alt="频道页顶部：大圆头像、频道名、订阅人数与订阅按钮，以及前两个操作胶囊"> | <img src="docs/screenshots/04-channel-scrolled.png" width="300" alt="频道页向下滑动后：稍后看、下载和分享胶囊"> |
| 左侧 108px 大头像；右侧依次是频道名、订阅人数和订阅按钮。 | 向下滑看到稍后看、下载、分享；顶部标题栏和页码圆点保持固定。 |

### 实现细节

```mermaid
flowchart LR
    WATCH["安卓智能手表<br/>Android 8.1+ · 无需 GMS"] --> UI["WatchView<br/>自定义 Canvas 界面"]
    UI --> MAIN["MainActivity<br/>生命周期 · 播放器 · Pager"]
    MAIN --> AUTH["GoogleAuth<br/>设备码 OAuth"]
    AUTH --> YT["YouTube Data API v3<br/>只读"]
    MAIN --> INV["Invidious 实例<br/>搜索 · 元数据 · 流"]
    INV --> MEDIA["VideoView / MediaPlayer"]
    MAIN --> MEDIA
    MAIN --> BG["BackgroundAudioService<br/>前台服务"]
```

- **界面**——[`WatchView.java`](wristtube-app/src/com/wristtube/app/WatchView.java) 负责全部屏幕：布局、点击区域、惯性滚动、三页 Pager 和所有 Canvas 绘制；没有 XML 布局。
- **播放**——[`MainActivity.java`](wristtube-app/src/com/wristtube/app/MainActivity.java) 协调 `VideoView`/`MediaPlayer`、音频队列与前进/后退栈、进度保存、前台服务和错误恢复。如果声音已经在播放，但 4.5 秒后还没有首帧渲染，看门狗会在当前位置重建一次播放器。
- **数据**——[`Backend.java`](wristtube-app/src/com/wristtube/app/Backend.java) 通过一组带故障回退的公共 Invidious 实例获取搜索、推荐、评论、频道数据和音视频流。直链 `googlevideo` 会先探测；失败后改走实例的本地代理。
- **登录**——[`GoogleAuth.java`](wristtube-app/src/com/wristtube/app/GoogleAuth.java) 实现设备码授权、令牌刷新、撤销和只读 YouTube Data API 调用。
- **本地保存**——[`Prefs.java`](wristtube-app/src/com/wristtube/app/Prefs.java) 用 App 私有的 `SharedPreferences` 保存历史、稍后看、最近搜索、设置、播放位置和 OAuth 令牌。
- **左滑退出之谜**——手表框架把 `android.R.id.content` 换成了 `com.android.internal.widget.SwipeDismissLayout`；它会在 `onBackPressed` 之前拦截横滑并结束 Activity。`MainActivity.disableSystemSwipeDismiss()` 找到该视图并反射调用 `setDismissable(false)`，此后全宽横滑都交给自定义 Pager。详情页里系统返回键会被忽略，左上角箭头才是明确出口。
- **后台收听**——[`BackgroundAudioService.java`](wristtube-app/src/com/wristtube/app/BackgroundAudioService.java) 是一个低优先级的常驻通知前台服务。`MediaPlayer` 本体仍由 `MainActivity` 持有；服务负责在界面退到后台或息屏时保活进程。

<a id="build-zh"></a>

### 从源码构建

**环境要求：** Windows 10/11、Python 3.8+；首次运行工具链脚本需要联网。不需要 Android Studio 或 Gradle。

1. **准备你自己的 Google OAuth 客户端（构建可以不填，但登录需要）。**
   - 在 Google Cloud 新建项目并启用 **YouTube Data API v3**。
   - 配置 OAuth 同意屏幕；如果应用仍处于 **Testing**，在 **Test users** 里加入你的 Google 账号。
   - 新建 OAuth 客户端 ID，类型选 **TVs and Limited Input devices**。
   - 复制示例文件并填入真实值：

     ```powershell
     Copy-Item wristtube-app\assets\oauth_client.example.json wristtube-app\assets\oauth_client.json
     ```

     真正的 `oauth_client.json` 已被 `.gitignore` 忽略。请不要提交或分享它——构建出的 APK 会包含同样的凭据。

2. **准备工具链并构建。**

   ```powershell
   python build-env\setup_env.py
   python build-env\build_apk.py
   ```

   `setup_env.py` 会下载 JDK 17 与 Android 命令行工具，接受 SDK 许可，并在 `build-env/` 下安装 Platform 34 和 Build-Tools 34.0.0。`build_apk.py` 负责资源编译、Java 编译、dex、对齐、用本地 debug 密钥签名，最终输出：

   ```text
   build-env\out\WristTube-v0.5.2-debug.apk
   ```

   没有 `oauth_client.json` 也能构建，但 Google 登录功能不可用，需补上后才能登录。

3. **通过 ADB 安装到手表。**

   ```powershell
   adb install -r build-env\out\WristTube-v0.5.2-debug.apk
   adb shell am start -n com.wristtube.app/.MainActivity
   ```

   手表需开启开发者模式 / USB 调试。请用 `adb connect`（Wi-Fi 调试）或 USB 连接你自己的设备。

### 隐私与安全

- **权限范围：** 仅 `https://www.googleapis.com/auth/youtube.readonly`。腕上放映室看不到你的 Google 密码，也不能订阅、点赞、评论、上传或修改你的 YouTube 数据。
- **本机数据：** 令牌、历史、稍后看、搜索记录和播放位置都保存在 App 私有存储中；没有自建账号系统，也没有项目自营后端。
- **网络：** 元数据和流来自 Google API、`googlevideo`/`ytimg` 主机以及公共 Invidious 实例；未内置统计 SDK、广告网络或遥测客户端。
- **权限：** `INTERNET`、`ACCESS_NETWORK_STATE`、`WAKE_LOCK`、`FOREGROUND_SERVICE`、`RECORD_AUDIO`。麦克风权限只在你启动语音搜索时申请；键盘搜索不需要它。（测试手表上的系统语音识别没有返回结果，实际可靠的是键盘搜索。）
- **明文流量：** Manifest 允许明文 HTTP，因为部分回退 Invidious 实例只有 HTTP。如果你介意，请只在可信网络下使用。
- **OAuth 页面：** [主页](https://byliew07.github.io/wristtube-oauth/) · [隐私政策](https://byliew07.github.io/wristtube-oauth/privacy.html) · [服务条款](https://byliew07.github.io/wristtube-oauth/terms.html)。

### 已知限制

- **OAuth 仍在 Testing 模式。** 原始配置只有明确加入测试名单的账号能登录，refresh token 约 7 天过期；自行构建请换成自己的 OAuth 客户端。要让其他账号登录，需要把应用发布到 Production。
- **YouTube 集成是只读的。** 当前版本的「喜欢」只切换本地按钮状态，「稍后看」存在本机（不是 YouTube 的稍后看），「订阅」提示后续开放，「下载」是占位功能，评论只读；「分享」会调起 Android 分享面板并附带 `youtu.be` 链接。
- **依赖公共 Invidious。** 搜索、推荐、流和评论都依赖志愿者运行的实例，可能很慢、被限流、不可用或消失；App 会在内置列表里重试，但无法保证可用。
- **播放限制。** 渐进式 MP4 基本固定在 360p 左右；直播和没有渐进流的视频无法播放；画质设置目前只保存偏好。音频模式直接复用整段 MP4，因此并不省流量。
- **后台收听功能较少。** 没有 `MediaSession`、锁屏界面或通知栏播放控制；从多任务划掉或强杀会停止播放；部分手表固件可能限制通知显示。
- **设备专属手势修复。** 反射禁用 `SwipeDismissLayout` 依赖手表的框架类；如果固件更新后类不存在或改名，横滑可能又会触发系统退出。
- **黑屏恢复是尽力而为。** 禁用系统滑动布局加上 4.5 秒首帧看门狗，改善了测试设备的起播表现，但持续黑屏是否彻底解决还缺少充分验证。欢迎提供可复现的视频和操作步骤。
- **音频功能还缺最终实机复验。** 音频页上一首/下一首和后台收听已经实现并包含在 v0.5.2 中，但专门的最终真机验证与新版音频页截图尚未完成；画廊因此故意不放旧版音频页截图。
- **界面语言。** App 内界面目前只有中文，本 README 提供中英双语；UI 多语言尚未实现。
- **目前只在一台机型上验证。** 已在小天才 Z8（Android 8.1、320×360、armeabi-v7a）上实测；界面会随屏幕缩放，但其他品牌、屏幕比例和固件仍未验证，欢迎反馈。APK 使用 debug 签名。

### 路线图

- [x] 可上下滚动、更宽松的频道页（v0.5.2，真机验证）
- [ ] 音频上一首/下一首和后台收听的最终真机复验与新版截图
- [ ] 可选的 MediaSession / 通知栏播放控制
- [ ] 真正的订阅/点赞写入（需要更广的 OAuth 权限并重新设计授权流程）
- [ ] 英文界面，以及更多 Android 8.1 手表的社区测试

### 致谢与许可

- 字体、图标、占位图片、截图和第三方服务见 [`docs/CREDITS.md`](docs/CREDITS.md)；许可证全文见 [`docs/licenses/`](docs/licenses/)。
- 腕上放映室是独立的业余项目，**与 Google、YouTube 或任何手表厂商没有关联**，也未获得其背书。
- 项目代码暂未选择开源许可证，公开仅供查看与参考；第三方组件仍分别适用其自身许可证。© 2026 Bryan Liew。

<p align="right"><a href="#english">back to top · 回到英文 ↑</a></p>
