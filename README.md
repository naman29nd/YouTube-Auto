<div align="center">

# YT Auto — YouTube for Android Auto (`naman29nd`)

**YouTube Auto by [naman29nd](https://github.com/naman29nd/YouTube-Auto) — Watch YouTube on your Android Auto car display with 1-tap Shizuku setup, in-phone video search & browse, steering wheel sync, double-tap seek gestures, and reverse-camera state preservation.**

<br />

<a href="https://github.com/naman29nd/YouTube-Auto/releases/latest/download/YT-Auto-Latest.apk">
  <img src="https://img.shields.io/badge/⬇_Download_Latest_APK-YT_Auto_Release-FF0000?style=for-the-badge&logo=android&logoColor=white" alt="Download Latest APK" height="48" />
</a>
&nbsp;
<a href="https://github.com/naman29nd/YouTube-Auto/releases/latest">
  <img src="https://img.shields.io/badge/Release_Notes_%26_Changelog-GitHub_Releases-1F2328?style=for-the-badge&logo=github&logoColor=white" alt="Release Notes" height="48" />
</a>

<br />
<sub>One-click direct download of the latest signed release APK (`YT-Auto-Latest.apk`) — or browse <a href="https://github.com/naman29nd/YouTube-Auto/releases">all versioned releases (`YT Auto vX.Y.apk`)</a>.</sub>

</div>

---

## Features

* **Full YouTube Mobile Interface on Car Screen:** Projects `m.youtube.com` onto Android Auto using `NavigationTemplate`, `VirtualDisplay`, and a hardware-accelerated `WebView` with fullscreen support.
* **Reverse Camera Anti-Reload:** Detaches and rebinds the `VirtualDisplay` surface (`setSurface(null)` → `setSurface(surface)`) when your reverse camera takes over the screen, keeping your active video, search page, and timestamp intact and automatically resuming playback when you shift back into gear.
* **Double-Tap Seek & Touch Gestures:**
  * Double-tap **left 35%** of the car screen → rewind **-10s** (with on-screen HUD indicator)
  * Double-tap **right 35%** of the car screen → fast-forward **+10s**
  * Double-tap **center** → toggle **Play / Pause**
  * Smooth scroll and fling support for browsing feeds and comments (0ms tap delay when browsing).
* **Steering Wheel & Instrument Cluster Sync:** Uses Android's native `MediaSession` to route steering wheel **Next / Previous / Play / Pause** buttons and broadcast video title, channel name, and duration to compatible car gauge clusters (MID).
* **AMOLED Phone Companion Remote:**
  * **Remote Tab:** Live thumbnail, timeline scrubbing slider, Play/Pause, ±10s seek, Next/Previous, Refresh, resolution selector (`Auto` up to `2160p`), and Google account sign-in cookie sync.
  * **Search & Browse Tab:** Browse trending/music/podcasts/comedy videos right inside the phone app (with Shorts filtered out and endless scrolling), then tap any video to open it fullscreen on your car display, or paste any YouTube URL.
  * **Live Setup Doctor & 1-Tap Shizuku Fixer:** Automatically checks install source, Android Auto settings, and phone battery/OEM restrictions — and lets Shizuku fix and update everything on any Android phone without a PC.
  * **Settings Tab:** Connection guide, URL reset, driving safety controls, and built-in GitHub updater.
* **Built-in GitHub App Updater:** Check for new releases right inside **Settings → Check App Update**, read release changelogs, and download the latest APK in one tap (with an automatic backup saved to `Downloads/YT Auto/`).
* **Driving Safety Lock:** Monitors `CAR_SPEED` to pause playback and show a safety overlay while moving (with an optional Developer Mode override behind a 10-tap unlock and liability warning).

---

## How to Install & Use (Step-by-Step Guide)

> [!IMPORTANT]
> Because Android Auto blocks normal browser-installed apps, **do not install the APK directly by tapping it in Chrome or Google Drive**. Follow the steps below so YT Auto appears on your car screen.

### Step 1: Download the APK
Tap the big red **Download Latest APK** button at the top of this page on your Android phone (or download it on a PC if installing via USB `adb`).

### Step 2: Enable Android Auto Developer Settings & Unknown Sources
1. Open your phone's **Settings** and search for **Android Auto**.
2. Scroll all the way down to **Version** (or *Version and permission info*) and tap it **10 times** until it asks to allow **Developer settings** → tap **OK**.
3. Tap the **three dots (`⋮`)** in the top-right corner → open **Developer settings**.
4. Make sure:
   * **Application mode** is set to **Developer** (if left on *Release*, sideloaded apps may stay hidden).
   * **Unknown sources** is checked **ON**.
5. Go to **Settings → Apps → Android Auto → Force stop** (and **Storage → Clear cache**) once after changing these settings.

### Step 3: Install YT Auto (Choose One Method)

#### Method A — On Your Phone with King Installer (No PC Required)
1. Install **King Installer** on your phone.
2. Open King Installer, tap **Select file**, and choose the downloaded **`YT-Auto-Latest.apk`** / **`YT Auto v1.0.apk`** from your `Downloads` folder.
3. Follow the prompt to install.
   * *Note on **"App scan recommended"**:* Because this APK is self-signed outside Google Play, Google Play Protect may prompt **"App scan recommended"** on the first install. Tap **Scan app** once (~5–10 seconds) to let Play Protect clear it and proceed.

#### Method B — From a Computer via USB (`adb`) (Most Reliable)
Enable **USB Debugging** on your phone, connect via USB cable, and run:
```bash
adb install -r YT-Auto-Latest.apk
```

> [!WARNING]
> **Switching from an older Debug build?** Uninstall any older debug-signed copy of YT Auto from your phone first before installing the signed Release APK, otherwise Android will reject the update due to a different signing certificate.

### Step 4: Samsung / OEM Battery Fix (If It Doesn't Appear in the Car)
On Samsung Galaxy phones (One UI) and some other Android phones, aggressive battery savers disable background car services:
1. Open **Settings → Battery → Background usage limits**.
2. Check **Deep sleeping apps** — if **YouTubeAuto / YT Auto** is listed, remove it.
3. Add **YouTubeAuto** to **Never auto sleeping apps**.
4. Check **Settings → Security and privacy → Auto Blocker** (if turned on, it can interfere with sideloaded/USB apps).
5. Open **Android Auto Settings → Customize launcher** and ensure **YT Auto** is checked.

### Step 5: Connect & Sign In
1. Plug your phone into your car's Android Auto USB port (or connect wireless Android Auto) and open **YT Auto**.
2. **Optional Sign-In:** Scan the QR code shown on the car splash screen with your phone, or open the **YouTube Auto** app on your phone and tap **Sign In** to sync your YouTube subscriptions and watch history. Or tap **Use Guest Mode** on the car screen to watch without signing in.

---

## How to Update YT Auto
1. Open **YouTube Auto** on your phone → go to the **Settings** tab.
2. Tap **CHECK APP UPDATE** to check this GitHub repository for newer versions and view the changelog.
3. If an update is available, tap **DOWNLOAD & UPDATE**.
   * The app downloads the new APK and launches the installer, **and also saves a copy in `Downloads/YT Auto/`**.
   * *Important:* If Android Auto hides YT Auto after a direct in-app update, open **King Installer** and install the already-downloaded APK from `Downloads/YT Auto/` (or install via `adb install -r`).

---

## Building from Source & Testing with DHU (Developers)

### Prerequisites
* JDK 17 (e.g. Zulu 17)
* Android SDK (`compileSdk = 36`, `minSdk = 24`)

### 1. Build Debug APK
```bash
./gradlew assembleDebug
```

### 2. Build Signed Release APK
Create a `keystore.properties` file in the project root (ignored by `.gitignore`):
```properties
storeFile=release.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=YOUR_KEY_ALIAS
keyPassword=YOUR_KEY_PASSWORD
```
Place your keystore at `app/release.jks` and run:
```bash
./gradlew assembleRelease
```

### 3. Run Unit Tests
```bash
./gradlew testDebugUnitTest
```

### 4. Test on Laptop with Desktop Head Unit (DHU)
With your phone connected via USB Debugging:
```bash
adb forward tcp:5277 tcp:5277
$ANDROID_HOME/extras/google/auto/desktop-head-unit -c large_car_screen.ini
```

---

## Disclaimer
* **Safety First:** Watching video while driving is dangerous and illegal in most jurisdictions. By default, playback pauses automatically when the vehicle is in motion (`CAR_SPEED`). This app is intended for stationary/parked viewing, passengers, and personal testing.
* This project is an independent, unofficial open-source wrapper and is not affiliated with Google LLC or YouTube.
