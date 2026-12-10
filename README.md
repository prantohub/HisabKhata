# Hisab Khata

Accounting / ERP web app (`web/`) and its Android app (`app/`).

## Folders

| Folder | What it is |
|---|---|
| `web/` | The website: `index.html`, `api.php`, `sw.js`. Upload these to your hosting. |
| `app/` | Android app (Java). It opens your Hisab Khata website full-screen. |
| `.github/workflows/android.yml` | Builds the APK on GitHub on every push. |

## How the Android app works

The app opens your live website, so **every update you upload to the website shows in the app right away**. You don't need a new APK.

The app also adds things a plain phone browser view can't do:

- Report, invoice, voucher and challan pop-ups open inside the app, with **Close** and **Print / PDF** buttons
- `Print` and `Save as PDF` open Android's print screen, where you can pick a printer or **Save as PDF**
- Excel exports, backup `.zip` files and attached documents save to the phone's **Downloads** folder, with Open and Share buttons
- File pickers work (CSV import, logo upload)
- The camera works for attendance live photos, and so does location
- Links to Google Maps, phone numbers, WhatsApp and e-mail open in their own apps
- The phone's Back button closes pop-ups and goes back

**Server address:** the first time the app opens, it asks for the website address, for example `https://example.com/hisabkhata/`. To change it later, long-press the app icon and choose **Change server address**.
To build the address into the app so nobody has to type it, set a repository variable: GitHub → Settings → Secrets and variables → Actions → **Variables** → New variable `SITE_URL` = your address.

> The camera (attendance photo) only works when the site uses **https://**.

## Getting the APK

1. Push to `main` (or click **Actions → Build Android APK → Run workflow**).
2. Open the finished run and download **HisabKhata-APK** under *Artifacts* (it's a .zip with the .apk inside).
3. Copy the .apk to the phone, open it, and allow "install unknown apps" if Android asks.

**Releases:** push a tag such as `v1.0` (`git tag v1.0 && git push origin v1.0`). The APK is then attached to a GitHub Release, so it has a fixed download link.

### Signing key (one-time setup, needed for updates)

Android only installs an update over the old app when both are signed with the same key. Add these four **Secrets** under GitHub → Settings → Secrets and variables → Actions → **Secrets**:

| Secret | Value |
|---|---|
| `KEYSTORE_BASE64` | the long text from `KEYSTORE_BASE64.txt` |
| `KEYSTORE_PASSWORD` | the keystore password |
| `KEY_ALIAS` | `hisabkhata` |
| `KEY_PASSWORD` | same as the keystore password |

Keep `hisabkhata-release.jks` and its password somewhere safe, and **never commit it**. If you lose it, phones must uninstall the app before they can install a newer version. Without these secrets the workflow still builds, but it uses a throw-away key.

## Building on your own computer

Open the folder in Android Studio and press Run. Or, from a terminal with the Android SDK installed, run `./gradlew assembleDebug`.
