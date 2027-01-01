# Credits & third-party notices / 致谢与第三方许可

WristTube is a personal, non-commercial hobby project for Android smartwatches. It is **not affiliated with, endorsed by, or sponsored by Google LLC, YouTube, or any watch manufacturer**. Google, YouTube, Google Sans, Material Design, and Material Icons are trademarks or registered trademarks of their respective owners.

## Fonts and icons / 字体与图标

| Component | Use | License | Files |
|---|---|---|---|
| **Google Sans Flex** | UI typography in the app and in the README banner | SIL Open Font License 1.1 | `wristtube-app/assets/fonts/GoogleSansFlex.ttf` · [`GoogleSansFlex-OFL.txt`](licenses/GoogleSansFlex-OFL.txt) · [`GoogleSansFlex-TRADEMARKS.md`](licenses/GoogleSansFlex-TRADEMARKS.md) |
| **Material Icons Round** | Icon glyphs rendered on the Canvas | Apache License 2.0 | `wristtube-app/assets/fonts/MaterialIconsRound.otf` · `wristtube-app/assets/icons/codepoints.txt` · [`MaterialIcons-APACHE-2.0.txt`](licenses/MaterialIcons-APACHE-2.0.txt) |
| **Noto Sans SC** | Bundled Chinese default font in the app (subset: GB2312 + common Traditional Chinese + UI punctuation) and documentation artwork | SIL Open Font License 1.1 | `wristtube-app/assets/fonts/NotoSansSC-UI-VF.ttf` · `wristtube-app/assets/licenses/NotoSansSC-OFL.txt` · [`NotoSansSC-OFL.txt`](licenses/NotoSansSC-OFL.txt) · generated banner and gallery images |

Google Sans Flex and Noto Sans SC are redistributed under the SIL Open Font License 1.1; their copyright notices and license texts are included under `docs/licenses/` and in the app's `assets/licenses/` folder. Material Icons Round is redistributed under the Apache License 2.0; the full license text is included under `docs/licenses/`.

## Photography / 占位图片

The app bundles eight placeholder thumbnail photographs and a blurred variant (`audio_bg.jpg`) for offline/demo cards. They were downloaded from **Unsplash** and are used under the [Unsplash License](https://unsplash.com/license). They are placeholders for artwork the app would otherwise load from a video's thumbnail URL; they are not presented as original artwork.

| Local asset | Unsplash source |
|---|---|
| `city.jpg` | <https://images.unsplash.com/photo-1519501025264-65ba15a82390> |
| `lofi.jpg` / `audio_bg.jpg` | <https://images.unsplash.com/photo-1493225457124-a3eb161ffa5f> |
| `tech.jpg` | <https://images.unsplash.com/photo-1518770660439-4636190af475> |
| `mountain.jpg` | <https://images.unsplash.com/photo-1500530855697-b586d89ba3ee> |
| `food.jpg` | <https://images.unsplash.com/photo-1504674900247-0877df9cc836> |
| `space.jpg` | <https://images.unsplash.com/photo-1446776811953-b23d57bd21aa> |
| `watch.jpg` | <https://images.unsplash.com/photo-1523275335684-37898b6baf30> |
| `coffee.jpg` | <https://images.unsplash.com/photo-1495474472287-4d71bcdd2085> |

## Google sign-in artwork / Google 登录标识

`wristtube-app/assets/img/google_g.png` is the Google "G" sign-in mark for the "Sign in with Google" affordance. The app's dark login button is custom UI and does not imply partnership with Google.

## Services and data / 服务与数据

- **YouTube Data API v3** — used read-only for subscriptions, liked videos, and channel metadata after the user signs in with their own Google account.
- **Invidious** — an open-source alternative YouTube front-end. WristTube queries public Invidious instances for search, recommendations, video/audio streams, comments, and related videos. Those instances are run by volunteers, not by this project; their availability and privacy practices are outside this project's control. See <https://github.com/iv-org/invidious>.
- **Google OAuth** — the app uses the OAuth 2.0 device authorization flow ("TVs and Limited Input devices"). No Google password is handled by the app.

## Screenshots / 截图

The screenshots in [`docs/screenshots`](screenshots/) were captured on a physical 小天才 Z8 and are included to illustrate the interface. Video thumbnails, cover art, channel names, and comments visible inside the screenshots belong to their respective creators and rights holders. They appear only as incidental content of the running app; this repository does not redistribute any video or audio files.

## App icon / 应用图标

The WristTube icon (coral square with a dark play triangle) is original artwork created for this project.

## Project code / 项目代码

Copyright © 2026 Bryan Liew. No open-source license has been selected for the project code yet; it is published for viewing and reference. The third-party components listed above remain under their own licenses. / 项目代码暂未选择开源许可证，公开仅供查看与参考；上述第三方组件仍分别适用其自身许可证。
