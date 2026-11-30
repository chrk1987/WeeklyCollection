# WeeklyCollect

WeeklyCollect is an Android app for a field agent who collects loan instalments. The agent visits villages on fixed weekdays and collects weekly or monthly payments from customers.

- **Agenda** shows who is due each day and each week, with Paid / Partial / Pending / Overdue status.
- **Customers** keeps each customer's ID from the agent's book (e.g. `201`), contact details and finance accounts (loans). You can search by name, phone or Aadhaar, or by **Customer ID** only.
- **Collections** records payments and receipts. The app clears the oldest unpaid week first.
- **Reports** gives Home dashboards, a monthly report, CSV exports and a WhatsApp text statement.
- **Backup** works like WhatsApp: you sign in with Google, and the app backs up to Google Drive daily, weekly or monthly. You can restore the backup on a new phone. A JSON export/import and a local snapshot are also available.

Built with Kotlin, Jetpack Compose, Room and WorkManager. Min Android 7.0 (API 24), target Android 16 (API 36).

---

## 1. Install the app on a phone (no build needed)

If someone has given you the APK file (`app-debug.apk`):

1. Copy `app-debug.apk` to the phone, for example over WhatsApp, a USB cable or Google Drive.
2. Open the file on the phone. When asked, allow **Install unknown apps** for the app you opened it from (Files, Chrome, WhatsApp, …).
3. Tap **Install**, then **Open**.

On the first launch you will see the **Welcome** screen:

| Choice | Use it when |
|---|---|
| **Restore from Google Drive** | You used WeeklyCollect before. Sign in with the same Google account and confirm the restore. |
| **Start fresh** | You are new and want to enter your own customers. |
| **Explore with demo data** | You want to try the app with 10 sample customers. |

---

## 2. Build from source

### Requirements

- **JDK 17 or newer.** Android Studio's bundled JDK works.
- **Android SDK** with Platform 36. Install it through Android Studio or `sdkmanager`.
- **Internet access** the first time, so Gradle can download its dependencies.

You don't need to install Gradle. The project includes the Gradle wrapper (`./gradlew`).

### One-time setup

**1. Point the build at your Android SDK.** Create `local.properties` in the project root. This file is git-ignored.

```properties
sdk.dir=/home/<you>/Android/Sdk
```

The usual paths are:
- Linux: `~/Android/Sdk`
- macOS: `~/Library/Android/sdk`
- Windows: `C\:\\Users\\<you>\\AppData\\Local\\Android\\Sdk`

**2. Create the debug signing key.** The debug build is signed with `debug.keystore` in the project root. This file is git-ignored. If you don't have one, create it:

```bash
keytool -genkeypair -v -keystore debug.keystore \
  -storepass android -alias androiddebugkey -keypass android \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -dname "CN=Android Debug,O=Android,C=US"
```

> Google sign-in checks this key's SHA-1 (see [section 5](#5-google-drive-backup-setup-one-time)). If your team shares one `debug.keystore`, only one SHA-1 needs to be registered.

**3. (Optional) Add a `.env` file.** Copy `.env.example` to `.env` only if you need API keys. The app works without it.

### Build the APK

```bash
./gradlew :app:assembleDebug
```

The output is `app/build/outputs/apk/debug/app-debug.apk`.

On Windows, use `gradlew.bat` instead of `./gradlew`.

---

## 3. Run on a phone or emulator

### Real phone over USB

1. On the phone, open **Settings → About phone** and tap **Build number** 7 times to enable Developer options.
2. Open **Settings → Developer options** and turn on **USB debugging**.
3. Connect the phone by USB and accept the "Allow USB debugging?" prompt.
4. Check that the phone is listed, then install the app:

```bash
adb devices                       # your phone should appear as "device"
./gradlew :app:installDebug       # build + install
adb shell am start -n com.aistudio.weeklycollect.fintrack/com.example.MainActivity   # launch
```

You can also install an APK you already built:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

`-r` updates the app and keeps its data. To see the **Welcome** screen again, uninstall first: `adb uninstall com.aistudio.weeklycollect.fintrack`.

### Emulator

In Android Studio, open **Device Manager**, create a device (any phone, API 24+), and start it. Then run `./gradlew :app:installDebug`.

To use Google sign-in, pick a system image that has **Google Play** and sign in to a Google account on the emulator.

### Android Studio

Open the project folder (**File → Open → WeeklyCollection**). Wait for the Gradle sync, choose the `app` configuration and a device, then press **Run ▶**.

---

## 4. Run the tests

Most tests are JVM tests that run on Robolectric, so you don't need a device:

```bash
./gradlew :app:testDebugUnitTest                                              # all tests
./gradlew :app:testDebugUnitTest --tests "com.example.CustomerSearchTest"     # one class
./gradlew :app:testDebugUnitTest --tests "com.example.GoogleDriveBackupTest.uploadKeepsNewestFiveBackupsAndDownloadsLatest"
```

The HTML report is written to `app/build/reports/tests/testDebugUnitTest/index.html`.

Instrumented tests need a connected phone or emulator:

```bash
./gradlew :app:connectedDebugAndroidTest
```

---

## 5. Google Drive backup setup (one-time)

Google only allows **Sign in with Google** and Drive access for an app that is registered in Google Cloud. Until this setup is done, sign-in fails. Everything else in the app still works.

1. Open [Google Cloud Console](https://console.cloud.google.com) and create or select a project.
2. Go to **APIs & Services → Library**, find **Google Drive API** and click **Enable**.
3. Go to **APIs & Services → OAuth consent screen** and set it up:
   - User type: **External**. Fill in the app name and a support email.
   - Scopes: add `https://www.googleapis.com/auth/drive.appdata`.
   - While the app is in **Testing**, add the Gmail addresses that will use it under **Test users**.
4. Go to **APIs & Services → Credentials → Create credentials → OAuth client ID**, choose type **Android**, and enter:
   - **Package name:** `com.aistudio.weeklycollect.fintrack`
   - **SHA-1:** the SHA-1 of your signing key. Get it with:

     ```bash
     keytool -list -v -keystore debug.keystore -alias androiddebugkey -storepass android | grep SHA1
     ```

5. For release builds, add a **second** Android OAuth client with the SHA-1 of the release key. If you publish on Google Play with Play App Signing, use the **App signing key certificate** SHA-1 from Play Console.

You don't need a client ID in the code, Firebase, or `google-services.json`.

**Signed-in account and Sign out:** the **More** tab shows a **Google account** card right under the profile. It has the signed-in email, the backup status, and a **Sign out** button (or **Sign in** when not signed in). Sign out first saves everything to Drive, then clears the phone. After that you can sign in with the same or a different Google account.

**Where to find the backup controls:** **More → Backup & Restore → Google Drive Backup** has:
- Sign in with Google
- Back up now
- Restore
- Schedule (Off / Daily / Weekly / Monthly)
- A status line: **All changes are on Google Drive**, or **Changes not backed up yet**
- Sign out

**How backups work:**
- Backups are stored in a hidden, app-only folder in the user's Google Drive, the same way WhatsApp stores them. Drive keeps the latest five.
- Scheduled backups run in the background whenever the phone is online. The app also backs up about a minute after every change.
- **Restore** offers the newest backup first. **Choose another backup** lists every backup and rescue copy with its date and the phone it came from.
- Before a restore, the app saves the current data as a local snapshot. To undo a restore, use Quick Local Snapshot → Restore.
- Backups include customer phone and Aadhaar numbers. Use the agent's own Google account.

**Switching phones (one active phone per Google account):**

| Situation | What to do | What happens |
|---|---|---|
| The old phone works and is with you | On the old phone tap **Sign out**, then sign in on the new phone and restore. | Sign-out saves every change to Drive and reads it back to check it. Only then does it remove all data from the old phone. If it is offline or the backup fails, nothing is deleted. |
| The old phone is lost, stolen or broken | Sign in on the new phone with the same Google account and tap **Restore & use here**. | The new phone restores the newest backup and becomes the active phone. If the old phone ever comes online again, it is logged out. Any changes it had that were not on Drive are uploaded as a **rescue copy**, and then its data is wiped. The new phone shows a notice, and the rescue copy can be restored from **Choose another backup**. |

A phone that was logged out never overwrites the normal backup, and its data is only wiped once everything on it is safe on Drive.

---

## 6. Release build

The release build is signed with the upload key `my-upload-key.jks` (alias `upload`). The build reads the key's location and passwords from environment variables:

```bash
export KEYSTORE_PATH=/path/to/my-upload-key.jks   # defaults to ./my-upload-key.jks
export STORE_PASSWORD=...
export KEY_PASSWORD=...
./gradlew :app:assembleRelease                    # APK → app/build/outputs/apk/release/
./gradlew :app:bundleRelease                      # AAB for Play Store → app/build/outputs/bundle/release/
```

> Don't edit the `signingConfigs` blocks in `app/build.gradle.kts`. Google AI Studio needs them.

---

## 7. Troubleshooting

| Problem | Fix |
|---|---|
| `SDK location not found` | Create `local.properties` with `sdk.dir=...` (step 2.1). |
| `Keystore file ... debug.keystore not found` | Create the debug keystore (step 2.2). |
| `Unsupported class file major version` / JDK errors | Use JDK 17+: `export JAVA_HOME=/path/to/jdk-17`. |
| `adb devices` shows `unauthorized` | Unlock the phone and accept the USB debugging prompt. Replug the cable if needed. |
| `INSTALL_FAILED_USER_RESTRICTED: Install canceled by user` | The phone blocked the USB install, which is common on **Xiaomi / Redmi / POCO**. In **Developer options**, turn on **Install via USB** (this needs a Mi account sign-in, and sometimes a SIM card with mobile data) and **USB debugging (Security settings)**. Keep the phone unlocked and tap **Install** on the prompt. If that's not possible, run `adb push app/build/outputs/apk/debug/app-debug.apk /sdcard/Download/` and install the APK from the phone's Files app. |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | The installed copy was signed with a different key. Run `adb uninstall com.aistudio.weeklycollect.fintrack`, then install again. |
| Google sign-in fails or closes immediately | Finish [section 5](#5-google-drive-backup-setup-one-time). Check that the package name and SHA-1 exactly match the key the APK was signed with, and that your account is a test user. |
| "Google Drive error 403" | The Google Drive API is not enabled for the Cloud project. |
| "Google access expired. Sign in again" | Tap **Sign in again** on the Google Drive Backup card. |

---

## Project layout

```
app/src/main/java/com/example/
├── data/local/        Room entities, DAO, database (+ migrations), demo data seeder
├── data/repository/   WeeklyCollectRepository: only write path, JSON backup/restore
├── data/backup/       Google sign-in, Drive client, scheduled backup worker
├── domain/            Pure Kotlin: finance rules, schedules, dashboards, search, CSV exports
└── ui/                ViewModel, navigation, screens, shared components, theme
app/src/test/          Robolectric unit + Compose UI tests
```

See [CLAUDE.md](CLAUDE.md) for architecture details and business rules.
