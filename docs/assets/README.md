<h1 align="center">WristTube · 腕上放映室</h1>

<p align="center"><em>A tiny YouTube client for your wrist. · 装在手腕上的 YouTube。</em></p>

<p align="center"><a href="#english">English</a> · <a href="#zh">简体中文</a></p>

<p align="center">
  <a href="https://github.com/byliew07/WristTube/releases/latest"><img alt="Download latest APK" src="https://img.shields.io/badge/download-latest%20APK-FF6B4A?style=for-the-badge&logo=github&logoColor=white"></a>
</p>

<p align="center">
  <img alt="Android 8.1 / API 27" src="https://img.shields.io/badge/Android-8.1%20%2F%20API%2027-3DDC84?style=flat-square">
  <img alt="Java 8" src="https://img.shields.io/badge/Java-8-ED8B00?style=flat-square">
  <img alt="320 × 360" src="https://img.shields.io/badge/UI-320%20%C3%97%20360-FF6B4A?style=flat-square">
  <img alt="APK ~2.6 MB" src="https://img.shields.io/badge/APK-~2.6%20MB-FF6B4A?style=flat-square">
  <img alt="Version v0.6.0" src="https://img.shields.io/badge/version-v0.6.0-FF6B4A?style=flat-square">
  <img alt="Personal beta" src="https://img.shields.io/badge/status-personal%20beta-6B7280?style=flat-square">
</p>

<p align="center">
  <img src="docs/assets/banner.png" alt="WristTube — a lightweight YouTube client for Android smartwatches running Android 8.1+" width="100%">
</p>

<a id="english"></a>
## English

A lightweight YouTube client for **Android 8.1+ smartwatches**. No Google Mobile Services needed. The UI is drawn on a 320×360 Canvas and scales to the watch screen; the APK is about 2.6 MB.

**New in v0.6.0** — cached home/Popular feeds (instant launch, last feed stays visible offline), real 240p/360p/480p quality, Wi-Fi-only playback, persistent local likes, AudioFocus + headphone-unplug pause, notification/lock-screen playback controls, and an in-app 中文 / English switch.

- ▶️ **Video + audio** — playback, previous/next queue, and background listening when the screen is off. Notification/lock-screen play-pause, previous and next; pauses when headphones are unplugged or another app takes audio focus.
- 🔐 **Google sign-in, optional** — subscriptions and liked videos via a server-side OAuth proxy; browse, search and play without logging in.
- 🏠 **Built for a small screen** — cached home feed, Popular, search, history, watch later, 1:1 swipeable details pager, scrollable channel page.
- ⚙️ **Settings that work** — Auto (~360p) / 240p / 360p / 480p quality, Wi-Fi-only mode, autoplay, and 中文 / English.
- 🪶 **Small & dependency-free** — pure Java + custom Canvas; no AndroidX, Compose or GMS.

<a id="zh"></a>
## 简体中文

一款面向 **Android 8.1+ 安卓手表**的轻量 YouTube 客户端，无需 GMS。界面基于 320×360 画布并随手表屏幕缩放，安装包约 2.6 MB。

**v0.6.0 新变化** —— 首页/热门 feed 本地缓存（秒开，离线也能看到上次内容）、真正可选的 240p/360p/480p 画质、仅 Wi-Fi 播放、本机持久化「喜欢」、音频焦点与耳机拔出自动暂停、通知栏/锁屏播放控制，以及设置里的 中文 / English 切换。

- ▶️ **视频 + 音频**——视频播放、上一首/下一首队列；按 Home 或息屏后可后台收听。通知栏/锁屏支持上一首、播放/暂停、下一首；耳机拔出或其他应用抢占声音时自动暂停。
- 🔐 **Google 登录（可选）**——通过服务端 OAuth 代理读取订阅和喜欢的视频；不登录也能浏览、搜索和播放。
- 🏠 **为小屏幕设计**——首页 feed 缓存、热门、搜索、历史、稍后看、1:1 跟手的详情三页、可上下滚动的频道页。
- ⚙️ **真正生效的设置**——自动（约 360p）/ 240p / 360p / 480p 画质、仅 Wi-Fi 播放、自动连播，以及 中文 / English 切换。
- 🪶 **小、依赖少**——纯 Java + 自定义 Canvas，不用 AndroidX、Compose 或 GMS。

## Screenshots / 截图

<p align="center">
  <img src="docs/screenshots/01-home.png" width="250" alt="WristTube home">
  <img src="docs/screenshots/07-channel.png" width="250" alt="WristTube channel page">
  <img src="docs/screenshots/05-video-player.png" width="250" alt="WristTube player">
</p>

<p align="center"><a href="docs/screenshots/contact-sheet.png">All 16 screenshots (English UI) / 全部截图 →</a></p>

## Install / 安装

```bash
adb install -r WristTube-v0.6.0.apk
```

Download `WristTube-v0.6.0.apk` from [Releases](https://github.com/byliew07/WristTube/releases/latest), open **WristTube** on the watch, and optionally sign in with Google.  
从 [Releases](https://github.com/byliew07/WristTube/releases/latest) 下载 `WristTube-v0.6.0.apk`，安装后打开「腕上放映室」；Google 登录是可选的。

- **Tested on / 测试机型:** 小天才 Z8 · Android 8.1 · 320×360. Other Android 8.1+ watches are welcome — reports help. / 其他 Android 8.1+ 手表欢迎反馈。
- **Local vs YouTube / 本机与 YouTube:** Likes and Watch later are stored on the watch, not synced to YouTube. / 「喜欢」和「稍后看」保存在手表本地，不会写入 YouTube。
- **OAuth app:** in Production but not yet Google-verified — sign-in may show an “unverified app” warning and has a 100-user cap. / OAuth 应用已发布但尚未通过 Google 验证，登录时可能出现“未验证应用”提示，且 100 人上限。
- **Beta:** public build is debug-signed. Build steps, privacy notes, limitations and architecture are in the [Full guide / 完整说明](docs/FULL_GUIDE.md).

<p align="center"><a href="https://byliew07.github.io/wristtube-oauth/privacy.html">Privacy / 隐私</a> · <a href="https://byliew07.github.io/wristtube-oauth/terms.html">Terms / 条款</a> · <a href="https://github.com/byliew07/WristTube/issues">Feedback / 反馈</a></p>
