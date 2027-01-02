# API Browser

A tiny Android browser with a built-in **Network tab**. Open any website and
API Browser shows the API requests that website makes — method, status, and
the full endpoint URL — right on your phone, no PC or DevTools needed.

Built for developers who only have a phone and want to discover how a
website talks to its server: which endpoint it calls, what it sends
(payload), and what comes back (response).

## Features

- Address bar + WebView browser (desktop user agent, JavaScript on)
- Network panel capturing `fetch` / `XMLHttpRequest` API calls via injected
  JavaScript, plus resource requests
- Tap any request to see the full URL, method, status, payload, and a
  response preview — with a one-tap **Copy URL** button
- Filter: API calls only / everything, clear list, collapsible panel
- **APK tab**: pick any APK file and the app extracts the API endpoints
  hidden in its code — proper DEX string-table parsing, resources/assets/
  native-library string scans, host + path fragments for split endpoints,
  reconstructed host+path pairs, and base64 / URL-encoded decoding — each
  labeled in Burmese with what the API is for. Every zip entry is scanned
  regardless of name/extension (decoy images, native .so libraries), nested
  archives are opened recursively, XOR/reversed/separator-obfuscated URLs
  are recovered, and each endpoint shows which file inside the APK it was
  found in
- **Report export**: after analyzing an APK, tap **Report ထုတ်မယ်** to
  generate a compact Markdown analysis report (manifest, permissions,
  components, signing certificate, file structure, all endpoints grouped by
  domain, masked possible secrets, JSON summary) saved to Downloads and
  shareable — send that small file to an AI assistant instead of the big APK.
  Also available from saved History records
- Back button navigates WebView history first
- ~17 KB APK, zero dependencies, plain Java

## How it works

When a page loads, the app injects a small script that wraps
`window.fetch` and `XMLHttpRequest`, reporting each call (method, URL,
request body, status, response preview) back to the app through a
JavaScript bridge. Resource loads are also logged via
`WebViewClient.shouldInterceptRequest`.

Note: calls made before injection finishes may only appear as resource
entries, and some sites (e.g. Google sign-in) block WebViews.

## Build

Requires JDK 17 and the Android SDK (build-tools + a platform). No Gradle,
no dependencies — just `javac`, `d8`, `aapt2`, `zipalign`, `apksigner`:

```bash
export ANDROID_HOME=/path/to/android-sdk
export KEYSTORE_FILE=/path/to/apibrowser.keystore
export KEYSTORE_PASSWORD=...
export KEY_PASSWORD=...
./build.sh
```

This produces `API-Browser-v1.6.1.apk`.

## Signing

Every release is signed with the **same keystore** so updates install in
place. The keystore is stored in this repo only in encrypted form
(`ci/apibrowser-keystore.enc.b64`, OpenSSL AES-256-CBC + PBKDF2); the
decryption password and key passwords live in GitHub Actions secrets
(`APIBROWSER_ENCRYPTION_PASSWORD`, `APIBROWSER_KEYSTORE_PASSWORD`,
`APIBROWSER_KEY_PASSWORD`, `APIBROWSER_KEY_ALIAS`). The GitHub Actions
workflow decrypts the keystore at build time and signs the APK.

## License

MIT — see [LICENSE](LICENSE).

Developed by Hein Min Khant ([@Hein-Min-Khant](https://github.com/Hein-Min-Khant)).

## v1.4.0

- Clean light UI (iOS-settings style) with line icons, Light / Dark / System theme
- Myanmar / English language switch
- Shizuku integration: list installed apps and analyze their APK directly
  (Shizuku API 13.1.5 vendored in `lib/`, Apache License 2.0)
- Human-like usage guide for every endpoint, in Myanmar and English
- Developer: Hein Min Khant

## v1.5.0

- **Tools tab** with developer tools: JSON formatter/validator, Base64
  encode/decode, JWT decoder, MD5/SHA-1/SHA-256 hash, regex tester, URL
  encode/decode, and a timestamp converter — each with a copy button
- **Saved APIs**: save any discovered or tested API with a name, reopen it
  in the tester with one tap, or delete it
- **Export as code**: turn a request into a cURL command or Java / Kotlin /
  Python code, ready to copy or share
- Response viewer: syntax-colored pretty JSON, search inside the response,
  status + response time + size shown clearly
- Tester now shows fillable fields for URL query parameters (including
  empty ones like `?q=&page=`) and writes the values back into the URL

## v1.5.1

- **OTP Test** in the Tools tab: test a two-step OTP login flow — send an
  OTP, then confirm the code and see the token. Server URL, send/verify
  paths, phone/email and app key are editable and remembered on the device;
  the demo code returned by a demo server is filled in automatically

## v1.6.0

- **OTP Test expanded**: Send and Confirm each choose GET or POST; query
  parameters in the URL/path get fillable fields; custom headers (one
  `Name: value` per line) and a body template for POST; `{{phone}}`,
  `{{id}}`, `{{otp}}` and `{{email}}` placeholders work in the URL,
  headers and body. A full URL can be pasted into a path field. All of it
  is remembered on the device
- **AI Analyst** in the Tools tab: paste an API request, response or error
  (or reuse the last tester/OTP response) and Gemini AI explains it in
  simple Burmese — what it means, the status code, the likely cause and
  the next step. Bring your own Gemini API key (free from Google AI
  Studio); the model name is editable. Tokens, passwords and OTP codes
  are masked with `***` before anything is sent

## v1.6.1

- **AI Analyst model picker**: entering your Gemini API key automatically
  fetches every model available to that key (`GET /v1beta/models`) and
  shows them as a tappable list — display name plus model id, newest
  first, only models that support `generateContent`. Tap to select; the
  choice is remembered, and the last fetched list is cached on the device
  so it appears instantly next time. A "Fetch models" button refreshes
  the list, and the model field stays editable manually. No model name
  is hardcoded anymore
