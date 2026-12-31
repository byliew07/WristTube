/**
 * WristTube OAuth proxy — deployed as a Google Apps Script Web App.
 *
 * The Google OAuth client id/secret live only in this private Apps Script
 * project. The Android app sends a JSON POST with an action and a shared
 * client key; the script performs the device-code and refresh-token exchanges
 * with Google and returns Google's JSON response. Tokens are never logged or
 * stored here.
 *
 * Actions:
 *   {"action":"start"}                              -> Google device/code
 *   {"action":"poll","device_code":"..."}           -> token endpoint (device grant)
 *   {"action":"refresh","refresh_token":"..."}      -> token endpoint (refresh grant)
 *   {"action":"revoke","refresh_token":"..."}       -> revoke endpoint
 */

var CLIENT_ID = '__CLIENT_ID__';
var CLIENT_SECRET = '__CLIENT_SECRET__';
var APP_KEY = '__APP_KEY__';

var SCOPE = 'https://www.googleapis.com/auth/youtube.readonly';
var DEVICE_CODE_URL = 'https://oauth2.googleapis.com/device/code';
var TOKEN_URL = 'https://oauth2.googleapis.com/token';
var REVOKE_URL = 'https://oauth2.googleapis.com/revoke';

function doGet() {
  return jsonOut({ ok: true, service: 'wristtube-oauth-proxy' });
}

function doPost(e) {
  try {
    var req = {};
    if (e && e.postData && e.postData.contents) {
      req = JSON.parse(e.postData.contents);
    }
    if (String(req.key || '') !== APP_KEY) {
      return jsonOut({ error: 'invalid_client_key', error_description: 'Invalid client key' });
    }
    var action = String(req.action || '');
    if (action === 'start') return jsonOut(googlePost(DEVICE_CODE_URL, {
      client_id: CLIENT_ID,
      scope: SCOPE
    }));
    if (action === 'poll') {
      if (!req.device_code) {
        return jsonOut({ error: 'invalid_request', error_description: 'device_code required' });
      }
      return jsonOut(googlePost(TOKEN_URL, {
        client_id: CLIENT_ID,
        client_secret: CLIENT_SECRET,
        device_code: String(req.device_code),
        grant_type: 'urn:ietf:params:oauth:grant-type:device_code'
      }));
    }
    if (action === 'refresh') {
      if (!req.refresh_token) {
        return jsonOut({ error: 'invalid_request', error_description: 'refresh_token required' });
      }
      return jsonOut(googlePost(TOKEN_URL, {
        client_id: CLIENT_ID,
        client_secret: CLIENT_SECRET,
        refresh_token: String(req.refresh_token),
        grant_type: 'refresh_token'
      }));
    }
    if (action === 'revoke') {
      if (!req.refresh_token) return jsonOut({ ok: true });
      var response = UrlFetchApp.fetch(REVOKE_URL, {
        method: 'post',
        payload: { token: String(req.refresh_token) },
        muteHttpExceptions: true,
        headers: { Accept: 'application/json' }
      });
      var code = response.getResponseCode();
      return jsonOut({ ok: code >= 200 && code < 300 });
    }
    return jsonOut({ error: 'invalid_request', error_description: 'Unknown action' });
  } catch (err) {
    return jsonOut({ error: 'proxy_error', error_description: String(err) });
  }
}

function googlePost(url, payload) {
  var response = UrlFetchApp.fetch(url, {
    method: 'post',
    payload: payload,
    muteHttpExceptions: true,
    headers: { Accept: 'application/json' }
  });
  var text = response.getContentText();
  try {
    return JSON.parse(text);
  } catch (err) {
    return {
      error: 'proxy_upstream_error',
      error_description: 'Upstream HTTP ' + response.getResponseCode()
    };
  }
}

function jsonOut(obj) {
  return ContentService.createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}
