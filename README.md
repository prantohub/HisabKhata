# Hisab Khata

Hisab Khata is an accounting and ERP app for shops and companies: sales, purchase, stock, accounts and HR.
**Users sign in with their Gmail account, and their books are saved in a "Hisab Khata" folder in their own Google Drive.** No server is needed.

| Folder | What it is |
|---|---|
| `web/` | The app itself (`index.html`). It's packed into the Android app and can also be hosted as a website. |
| `app/` | The Android app (Java). It shows `web/index.html` full-screen and handles Google sign-in. |
| `.github/workflows/android.yml` | Builds the APK on every push. |
| `.github/workflows/website.yml` | Publishes `web/` with GitHub Pages so the app also works in a browser. |

## How it works

- **Sign in with Google.** The first person who signs in on a device is the owner (admin) on that device.
- **Storage.** The books are kept in `My Drive › Hisab Khata › HisabKhata-Data.json`. The app can only see files it created itself (the `drive.file` permission). It can't read anything else in the Drive. Google Drive keeps earlier versions of the file, so you can roll back from Drive if needed (right-click › Manage versions).
- **Several devices.** Sign in with the same Gmail on each phone or computer. Changes sync every few seconds, and edits made on two devices at once are merged.
- **Offline.** Everything works offline. Changes are uploaded when the connection is back.
- **Staff users.** In *Control Panel › User Management › Add New User*, enter the staff member's **Gmail**. The app shares the owner's data file with that Gmail. In *Manage User Access*, choose what they can open. The staff member signs in with their own Gmail. The first time, they tap "I am staff" and pick **HisabKhata-Data.json** in Google's picker. After that, they see only the allowed screens. To remove access, clear the Gmail, set the user Inactive, or delete the user. Staff can also log in with a user name and password on a device where the owner has signed in.
- **Employee self-service login has been removed.** It needed a shared server. Attendance, leave and payroll are entered from the owner's signed-in devices.
- **Backup.** *Control Panel › DataBase BackUp › Download Backup (.zip)* saves a copy to the device. *Restore* loads it back, and the restored data is saved to Drive as well. Old server backup zips restore too.
- **Moving from the old api.php server.** Open the old site, log in once so the data is on that device, then use *Download Backup*. In the new app, sign in with Google and *Restore* that zip.

## One-time setup: Google Cloud (about 15 minutes)

Google sign-in only works after you register the app with Google. This is free.

1. Go to <https://console.cloud.google.com/> and **create a project**, e.g. "Hisab Khata".
2. **APIs & Services › Library**: search for **Google Drive API** and click **Enable**.
3. **Google Auth Platform › Branding** (called "OAuth consent screen" in older menus): App name *Hisab Khata*, your support e-mail, and your developer e-mail. Audience: **External**.
4. **Data Access › Add or remove scopes**: add `.../auth/drive.file` and `.../auth/userinfo.email`. Both are non-sensitive scopes, so Google doesn't need to review the app.
5. **Audience**: while the app is in **Testing**, add the Gmail addresses that may sign in (up to 100). To let anyone sign in, click **Publish app**. Google may ask for a home page and a privacy policy link.
6. **Clients › Create client › Web application**. Name: *Hisab Khata Web*.
   - *Authorized JavaScript origins*: the address where the website is hosted, e.g. `https://hisabkhatabd.site.je` (and `https://prantohub.github.io`), plus `http://localhost:8000` if you test on your computer.
   - Copy the **Client ID**, which looks like `1234-abc.apps.googleusercontent.com`.
7. **Clients › Create client › Android**.
   - Package name: `com.prantohub.hisabkhata`
   - SHA-1 certificate fingerprint of the release key: `0C:92:82:6D:1B:62:C3:73:AC:28:5F:D9:B8:FC:A1:25:E2:74:8D:03`
   - (If you ever publish on Google Play with Play App Signing, add a second Android client with the SHA-1 from Play Console › App signing.)
8. In GitHub, go to **Settings › Secrets and variables › Actions › Variables** and add `GOOGLE_CLIENT_ID` = the **Web** Client ID from step 6.
   (Or paste it into `web/index.html`, in `<meta name="hk-google-client-id" content="...">`.)

Both the Android app and the website use the **Web** Client ID. The Android client from step 7 has no ID to copy. It only tells Google that APKs signed with your key are allowed.

### Staff Gmail login (Google Picker)

1. **APIs & Services › Library**: enable **Google Picker API**.
2. **APIs & Services › Credentials › Create credentials › API key**. Edit the key:
   - *Application restrictions*: **Websites**. Add `https://hisabkhatabd.site.je/*`, `https://prantohub.github.io/*` and `https://appassets.androidplatform.net/*` (the Android app).
   - *API restrictions*: **Google Picker API** only.
3. Put the key into `web/index.html`, in `<meta name="hk-picker-key" content="...">`. While it is empty, staff Gmail login is off.

## Signing key (needed for Google sign-in and app updates)

Add these **Secrets** under GitHub › Settings › Secrets and variables › Actions › **Secrets**. The values are in the private `Signing-Secrets-PRIVATE.txt` file:

| Secret | Value |
|---|---|
| `KEYSTORE_BASE64` | the long text |
| `KEYSTORE_PASSWORD` | the password |
| `KEY_ALIAS` | `hisabkhata` |
| `KEY_PASSWORD` | the password |

Without them, the APK is signed with a throw-away key. Google sign-in will then fail with "developer error 10", and updates won't install over the old app. Keep `hisabkhata-release.jks` and its password safe, and never commit them.

## Getting the APK

1. Push to `main` (or open **Actions › Build Android APK › Run workflow**).
2. Open the finished run and download **HisabKhata-APK** under *Artifacts*.
3. Copy the `.apk` to the phone and open it. Allow "install unknown apps" if Android asks.

To get a fixed download link, push a tag (`git tag v1.0 && git push origin v1.0`). The APK is then attached to a GitHub Release.

## Website

The site is live at **https://hisabkhatabd.site.je/** (InfinityFree hosting). Every push that changes `web/` uploads it by FTP (`.github/workflows/infinityfree.yml`). This needs three repository **Secrets**, taken from InfinityFree › Hosting Account › **FTP Details**:

| Secret | Value |
|---|---|
| `FTP_SERVER` | FTP hostname, e.g. `ftpupload.net` |
| `FTP_USERNAME` | FTP username, e.g. `if0_43669759` |
| `FTP_PASSWORD` | the hosting account (FTP) password |

Google sign-in at this address also needs it in the Web client: *Authorized JavaScript origins* `https://hisabkhatabd.site.je` and *Authorized redirect URIs* `https://hisabkhatabd.site.je/`. It also needs `https://hisabkhatabd.site.je/*` in the Picker API key's websites. The site must open over **https**.

The same files are also published to GitHub Pages:

**Settings › Pages › Source: GitHub Actions**. After the next push, the site is live at `https://<user>.github.io/<repo>/`. Add that origin (without the path) to the Web client's *Authorized JavaScript origins* in step 6.
In a browser, Google sign-in lasts about an hour. When it runs out, the status line at the bottom says so. Click it to sign in again. Your work stays safe on the device in the meantime.

## Building on your own computer

Open the folder in Android Studio and press Run. A debug build has a different SHA-1. If you want Google sign-in in debug builds, add it as one more Android client (Android Studio shows it under *Gradle › signingReport*).
