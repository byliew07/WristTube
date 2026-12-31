# WristTube OAuth proxy / OAuth 代理

The public Android build signs in with Google without shipping the OAuth client secret. The APK calls this small **Google Apps Script Web App**, which performs the device-code, refresh-token and revoke requests against Google on the app's behalf. The secret stays in the private Apps Script project; the repository only holds the public proxy URL and shared app key.

**Public build:** this repository's `wristtube-app/assets/oauth_proxy.json` is already configured for the WristTube proxy. You do not need to deploy anything to install the release APK or build from source.

## Deploy your own (optional) / 自行部署（可选）

1. Open <https://script.google.com> and create a new project.
2. Replace `Code.gs` with [`apps-script/Code.gs`](apps-script/Code.gs).
3. Replace the three placeholders with your Google OAuth client id/secret and a random shared app key. The OAuth client must be of type **TVs and Limited Input devices** and have the YouTube Data API v3 enabled.
4. Deploy → **New deployment** → **Web app**.
   - Execute as: **Me**
   - Who has access: **Anyone**
5. Authorize the script (Google will ask for permission to make external requests).
6. Copy the Web app URL and put it with your shared key in `wristtube-app/assets/oauth_proxy.json`:

   ```json
   {
     "proxy_url": "https://script.google.com/macros/s/…/exec",
     "proxy_key": "your-random-shared-key"
   }
   ```

7. Put your own client id/secret in the Apps Script project only. Do **not** commit them. If you add `wristtube-app/assets/oauth_client.json` for direct mode, the app prefers direct mode over the proxy.

## API

`POST` JSON to the `/exec` URL:

| Body | Result |
|---|---|
| `{"action":"start","key":"…"}` | Google device-code response (`device_code`, `user_code`, `verification_url`, …) |
| `{"action":"poll","key":"…","device_code":"…"}` | Google token response, or `authorization_pending` / `slow_down` / error |
| `{"action":"refresh","key":"…","refresh_token":"…"}` | Google token response |
| `{"action":"revoke","key":"…","refresh_token":"…"}` | `{"ok":true}` |

`GET` returns a small health JSON.

## Security notes

- The client secret stays in this private Apps Script project and is never returned to the app.
- The shared app key is embedded in the public APK; it is a basic gate, not a confidential secret. The proxy only allows the fixed `youtube.readonly` scope and the four fixed actions above.
- The proxy does not log or store access tokens, refresh tokens, device codes, or user data. Tokens pass through Google's Apps Script infrastructure while being relayed.
- The proxy is a personal-project convenience. It is not a general-purpose OAuth broker and comes with no uptime or security guarantee.

## 中文说明

公开版 APK 不包含 Google OAuth 的 client secret。App 只保存代理地址和共享 app key，通过这个 Google Apps Script Web App 完成设备码、刷新令牌和撤销请求；client secret 只保存在私有的 Apps Script 项目里。

仓库自带的 `oauth_proxy.json` 已指向 WristTube 的公开代理，直接下载 Release 或从源码构建都不需要自己部署。要自建代理：新建 Apps Script 项目，粘贴 [`apps-script/Code.gs`](apps-script/Code.gs)，填入自己的 OAuth 客户端 id/secret 和随机共享 key，部署为“执行身份：我 / 访问权限：任何人”的 Web App；授权脚本后把 `/exec` 地址和 key 写入 `oauth_proxy.json`。不要把 client secret 提交到仓库。

共享 app key 会打进公开 APK，只是基础门槛，不是机密；代理只允许固定的 `youtube.readonly` 权限范围和四个固定动作，不记录、不存储令牌或用户数据。
