# Hisab Khata: project notes

Read this first when you pick up the project in a new chat or a new Claude account.
It says what exists, where it lives and how the parts fit. **No passwords or keys are in this file.**

Owner: Pranto Rahman (GitHub `prantohub`). Support e-mail: dailyhisabkhata@gmail.com. Reply to him in **Bangla** for technical and setup work.

---

## 1. What Hisab Khata is

An accounting / ERP web app for shops and companies: sales, purchase, returns, stock and serial/IMEI, RMA, accounts and vouchers, HR and attendance, many branches.

- It runs in three places:
  - **Website:** https://hisabbd.pages.dev/ (main, Cloudflare Pages project `hisabbd`, auto-deploys `web/` from `main`). https://hisabkhatabd.site.je/ (InfinityFree) and https://prantohub.github.io/HisabKhata/ are also kept working.
  - **Android app:** a WebView around the same page.
  - **Windows app:** a launcher that opens the website in its own Edge window.
- **No server stores the data.** Each owner's books are saved in their own Google Drive.

## 2. Files in this repo

| Path | What it is |
|---|---|
| `web/index.html` | The whole app (about 1 MB: HTML, CSS and JS in one file). Build marker: `<meta name="hk-build">` and `HK_BUILD`. Bump both on every change. |
| `web/privacy.html` | Privacy policy, English and Bangla. |
| `web/sw.js` | Service worker for the website. It is skipped inside the Android app. |
| `app/` | Android app (Java). The `web/` folder is bundled as assets. |
| `app/.../MainActivity.java` | Main app class, described in section 6. |
| `app/.../Updater.java` | In-app updates: checks GitHub Releases, shows a live download window, installs. |
| `app/.../ScannerActivity.java` | Camera barcode and QR scanner (CameraX + ML Kit). |
| `app/src/main/assets/hk_bridge.js` | Injected into the page at start. Handles print, downloads, `window.open`, the version line with "Check for update" and the website link, and the camera scan buttons. |
| `desktop/` | Windows app: `HisabKhata.cs` (launcher), `setup.iss` (Inno Setup installer), `HisabKhata.ico`. |
| `.github/workflows/` | Build and publish workflows, described in section 7. |

## 3. Storage and sign-in (inside `web/index.html`)

- **Data file:** the Drive file is `Hisab Khata/HisabKhata-Data.json`, holding `{app, ts, data}`. `data` holds every `localStorage` key that starts with `hisabkhata.`.
- **Sync:**
  - The page keeps everything in `localStorage`.
  - `localStorage.setItem` is wrapped: any change marks the books dirty and pushes them to Drive.
  - `gdApi` stands in for the old `api.php` actions `get`, `ts` and `put`.
  - Conflicts are found with `base` against `ts`, then a three-way merge (`mergeAll`).
- **Google sign-in:**
  - Android uses Credential Manager plus AuthorizationClient, through the bridge `HKAndroid.googleToken`.
  - Browsers use the OAuth implicit flow by full-page redirect. The GIS pop-up failed on tablets.
  - Scopes are `drive.file` and `userinfo.email`. Both are non-sensitive, so the Google app is in production with no verification.
- **Login page:**
  - "Sign in / Register" tabs: Gmail plus password, and "Forgot password?".
  - "Continue with Google" button.
  - QR login (browsers).
  - Download buttons for Android and Windows (browsers).
  - Swinging diagonal panel between Sign in and Register (2026-12-25): styles `.lx-*`, function `lxGo(tab)`, which plays the motion and calls `auTab(tab)` while the panel covers the form. Side by side from 901px wide, a slanted band on top of the card below that. Skipped with reduced motion.
  - Shopkeeper scene (2026-12-25): he walks in, puts a red ledger down, it grows and opens, and the login form comes out of it while he jumps to his place. Original 3D character, frames in `web/icons/lx-man.webp`, rendered by `tools/lx-man/man.c` and packed by `tools/lx-man/sheet.py`. Plays each time the login page opens (not on the way back from Google), any touch or key skips it. Without the image the page works as before.
- **Password sign-in:**
  - It works on a device that already opened the books once with Google.
  - The admin password is `hisabkhata.auth`. A staff password is the `hash` field of their user record.
  - Register and Forgot password prove the Gmail with Google first, then save the password.
- **Staff access:**
  - In User Management the admin adds a staff Gmail, and the app shares the Drive file with that Gmail (writer).
  - The staff member signs in with their own Gmail and picks the shared file once in the Google Picker. `drive.file` only allows that file after it has been picked.
  - Permissions are set in Manage User Access. The **Dashboard** permission controls whether the dashboard figures are visible.
- **QR login:**
  - The desktop page shows a QR code. The phone app scans it and sends the session.
  - The session is end-to-end encrypted (ECDH P-256 + AES-GCM) and relayed through Firebase Realtime Database at `/qr/<sid>`.
- **Restore:** Database Backup restores an HK data zip (`hk_data/d.json`), saves it to Drive, then reloads the page.
- **Send WhatsApp:**
  - Available on Sales, Sales Return, Purchase and Purchase Return.
  - The invoice HTML is drawn to a PDF in the page (SVG foreignObject, then canvas, then a hand-built PDF). No library is used.
  - Android: `HKAndroid.shareWhatsApp` opens the party's WhatsApp chat with the PDF attached.
  - Phone browser: the share sheet.
  - Computer: the PDF is downloaded and wa.me opens.
- **Quick add (2026-12-25):** floating plus on the dashboard (`#fab`, list `FAB`, functions `fab*`). Opens New Sale, New Purchase, Payment / Receive / Journal Voucher and Add Customer (Credit Customer) through `openScreen`. Users see only the entries they may open.

## 4. Public IDs (already in the page, not secret)

- Google Cloud project: `hisab-khata-517317` (number 1035027153778).
- The OAuth web client ID, Picker API key and Firebase RTDB URL are in `web/index.html` meta tags: `hk-google-client-id`, `hk-picker-key`, `hk-relay-url`.
- **OAuth web client:**
  - JavaScript origins: `https://prantohub.github.io`, `https://hisabkhatabd.site.je` and `https://hisabbd.pages.dev`.
  - Redirect URIs: `https://prantohub.github.io/HisabKhata/`, `https://hisabkhatabd.site.je/` and `https://hisabbd.pages.dev/`.
- **Android OAuth client:** package `com.prantohub.hisabkhata` (it was `com.hisabkhata.app` before 2026-12-18; that name is taken on Uptodown), using the SHA-1 of the release signing key.
- **Picker key website restrictions:** the two sites above, each with `/*`.

## 5. GitHub secrets (names only)

| Secret | Used for |
|---|---|
| `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` | Signing the Android APK. The owner keeps the `.jks` file and the password note privately. Never commit them. `.gitignore` excludes `*.jks`. |
| `FTP_SERVER`, `FTP_USERNAME`, `FTP_PASSWORD` | Upload to InfinityFree hosting (`htdocs`). |

The repository variable `GOOGLE_CLIENT_ID` is used by `website.yml`.

## 6. Android app details

- AGP 8.7.3, compileSdk 35, minSdk 26.
- Page URL: `https://appassets.androidplatform.net/assets/index.html`, served by WebViewAssetLoader.
- **Bridge `HKAndroid`:** `print`, `saveDataUrl`, `toast`, `googleToken`, `googleClearToken`, `googleSignOut`, `appVersion`, `checkUpdate`, `scanBarcode`, `scanQr`, `shareWhatsApp`.
- **Updates:**
  - Every signed build of `main` becomes GitHub Release `v1.0.N`, where N is the run number and also the versionCode, with asset `HisabKhata.apk`.
  - The app checks `releases/latest` at start, and on resume at most every 2 minutes.
  - When the API limit is hit, it falls back to the `releases/latest` redirect.
- **Icon:** `res/drawable-nodpi/ic_launcher_art.png` on background colour `#CD3E36`.

## 7. Workflows

| Workflow | When | What |
|---|---|---|
| `android.yml` | Push to `main` (not docs or desktop) | Builds a signed APK and publishes Release `v1.0.N`. |
| `infinityfree.yml` | Changes under `web/**`, or by hand | FTP upload of `web/` to InfinityFree, which serves hisabkhatabd.site.je. |
| `website.yml` | Changes under `web/**`, or by hand | GitHub Pages copy. |
| `windows.yml` | Changes under `desktop/**`, or by hand | Builds `HisabKhata.exe` and `HisabKhata-Setup.exe`, and uploads them to the pre-release tagged `windows`. |

Windows download: https://github.com/prantohub/HisabKhata/releases/download/windows/HisabKhata-Setup.exe
Android download: https://github.com/prantohub/HisabKhata/releases/latest/download/HisabKhata.apk

## 8. Working habits that worked well

- After editing `web/index.html`, check every inline script parses. Use node with `new Function(...)` on each `<script>` block.
- Test flows with Playwright, with Drive, Google and `HKAndroid` mocked. Then push and watch the Actions runs.
- Answer the owner in Bangla. Keep steps short and phone-friendly, because he works from his phone.

## 9. Known open points

- The Google Drive of `orponpranto@gmail.com` was full (storageQuotaExceeded). Saving fails until space is freed.
- The Windows app has no code-signing certificate. Windows SmartScreen asks: More info › Run anyway.
- WhatsApp sending still needs the user to tap **Send**. Fully automatic sending would need the paid WhatsApp Business API and a server.

## Admin panel (Phase 1, 2026-12-18)
- Code: `web/index.html`, block "Admin panel (Firebase)" (functions `adm*`), styles `.adm-*`, topbar button `#admBtn`.
- Owner: dailyhisabkhata@gmail.com. Admins added by the owner live in RTDB `admins/<email with . as ,>`.
- Firebase sign-in: Google access token → `accounts:signInWithIdp` (key in meta `hk-fb-key`), token cached in localStorage `hk.fb`.
- Data: `users/<uid>` (email, company, login, first, last, plat, dev, os, ver, `adm/{blocked, revoked/<sid>}`), `sessions/<uid>/<sid>` (start, seen, out, device).
- Rules: `firebase-rules.json` (paste into Firebase console › Realtime Database › Rules). Users write only their own entries; `adm` and `admins` are admin-only.
- Blocked / signed-out devices are checked on entry, every 5 minutes and when the app comes back to the front.
- Phase 2 (2026-12-19): notices/all + notices/u/<uid> (bell + banner; NoticeWorker shows broadcasts on Android hourly), tickets/<uid>/<id> (Help & Support in the bell, Support tab), config/public {faq,terms,privacy,maint} (Settings tab; terms.html and privacy.html read it), logs (window errors, 30-day cleanup), CSV export.
- Phase 3 (2026-12-19): config/public/plan {trialDays,price,periodDays,bkash,nagad,features,launch}; users/<uid>/adm {trialDays,premUntil}. Trial starts at max(first sign-in, launch 19 Dec 2026). Owner device writes hisabkhata.plan into the books (staff read it). Gates: admPremOk(key) in openScreen (by menu prefix), txWhatsApp, staff share, QR scan. Plan read live from Firebase each open (owner: users/<uid>; staff: users/<ownerUid>/first+adm, uid kept in hisabkhata.plan); local copy only offline. QR relay write is checked against the plan in the rules.

## Google Search Console
- Property `https://hisabbd.pages.dev` verified (HTML file method, owner dailyhisabkhata@gmail.com).
- **Never delete `web/google0ca96aa766177311.html`**, or the site loses verification.
- SEO files: `web/robots.txt`, `web/sitemap.xml` (update lastmod when pages change), meta description / Open Graph / JSON-LD in `web/index.html` head, share image `web/og-image.jpg`.
- Keyword landing pages (pos-software, accounting-software, inventory-software, baki-khata, dokan-hisab, billing-software) are generated by `python3 tools/seo-pages.py`, which also rewrites `web/sitemap.xml`. Edit the text in that script, not the HTML files.

## InfinityFree (hisabkhatabd.site.je)
- Since Dec 20 2026 InfinityFree deleted `index.html` on the server right after each upload, so the old address showed the InfinityFree default page.
- It now only redirects (301) every path to https://hisabbd.pages.dev/ through `/htdocs/.htaccess`, uploaded by `.github/workflows/infinityfree.yml`. The app itself is no longer uploaded there.

## Android home screen widgets (Dec 2026, phase 1)
- Six real launcher widgets in `app/src/main/java/com/hisabkhata/app/widgets/` (Java + RemoteViews, no new libraries):
  BalanceWidget, FlowWidget (money in/out, period chip), DueWidget, QuickWidget (opens forms, never saves), MonthlyWidget (6-month chart, month chip), CashBankWidget.
- Figures are worked out by the page with the app's own code (`hkwData()` in web/index.html: position(), isCalc()) and sent with `HKAndroid.widgetData(json)` after any save (2.5 s debounce), on start and every 30 s if changed. Only the admin's figures are sent; employees get Quick Actions only.
- Stored in app-private SharedPreferences `hk_widget` (no tokens). Logout (showLogin) calls `HKAndroid.widgetClear()`, which drops the figures and hides amounts again.
- Amounts are hidden by default per widget (`show_<id>`); eye toggles. Each widget's settings are keyed by its AppWidget ID and removed in onDeleted.
- Tapping a widget opens MainActivity with extra `hk_widget_open` ({reg,rep} = report preselected, or {p:[path]}); the page collects it with `HKAndroid.takeOpen()` (hkwOpenPending).
- Refresh button asks the running page for fresh figures (`hkwPushNow`); with the app closed it redraws the last saved figures.
- Phase 2 (not done yet): customisation screen (theme, colours, radius, text size, layout, transparency, account choice/order, global hide-all).
