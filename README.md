# SecureCall — Offline Local Wi-Fi & Hotspot Voice Calling App

**Package:** `com.securecall.offline`  
**Minimum Android:** Android 8.0 (API 24+ build floor, optimized for 3GB RAM & Android 13+)  
**Languages:** English & नेपाली (Nepali)

SecureCall is an offline Android voice calling and encrypted messaging app built with **Kotlin** and **Jetpack Compose**. Nearby Android devices can communicate over a **Portable Hotspot**, **local Wi-Fi network**, or **Wi-Fi Direct** without mobile data, internet access, Google Login, or OTPs.

---

## Core Screens & Features

1. **Original SecureCall Logo & Launcher Icon** (`ic_launcher`, `SecureCallLogoMark`)
2. **Splash Screen** — Animated dark neon branding (`Connect • Talk • Stay Private`)
3. **Loading Screen** — Smooth initialization while local DataStore preferences load
4. **Create Account Screen** — Local offline registration with **Full Name** and validated **Phone Number** (no Google account, no password, no OTP, no internet, no ownership claims)
5. **Login Screen** — Quick re-entry with saved offline profile or matching local name/number
6. **Home Dashboard** — Live connection status badge, profile card, 2×2 action tiles (`Contacts`, `Dialer`, `Call History`, `Settings`), Hotspot Host controls, QR Code display, NSD/mDNS discovery, and Wi-Fi Direct peer list
7. **Contacts Screen** — Search connected users, custom local nicknames, Host user removal/kick, and encrypted session chat (group & direct messages)
8. **Dialer Screen** — Classic keypad dialer with quick-dial chips for connected peers
9. **Incoming Call Screen** — Full-screen call alert with pulse ring, waveform bars, Accept & Reject actions
10. **Active Call Screen** — Full-duplex encrypted voice call (`16 kHz` PCM over UDP, hardware AEC/NS/AGC), live timer, Mute, Speaker, End Call, and automatic connection-lost reconnect handling
11. **Settings Screen** — English / नेपाली toggle, ringtone & vibration toggles, mic noise suppression, default speaker toggle, phone number privacy toggle (hidden by default), 3GB RAM / Battery Saver toggle, Logout, Delete Account, and Offline Setup Guide
12. **Call History Screen** — Local Room database call log with call direction, duration, and encryption indicator

---

## Privacy & Offline Architecture

- **Phone numbers are hidden by default**: Entering a phone number creates a local identifier only and does **not** claim verified ownership. Other participants only see your phone number if you explicitly opt in inside **Settings**.
- **Ephemeral session state**: Active participant lists and session chat messages exist only while connected and are cleared on disconnect.
- **Transport Encryption**: **ECDH (`secp256r1`)** handshake + **AES-128-GCM** authenticated encryption on TCP control/chat messages and UDP voice frames.
- **Range Limits**: Works strictly over local Wi-Fi, Hotspot, or Wi-Fi Direct range (~10–50m depending on hardware and walls). No internet or long-distance calling is claimed.

---

## Two-Device Setup Instructions

### Method A: Wi-Fi Hotspot Mode (Recommended)
1. **Device A (Host)**:
   - Open Android **Portable Hotspot** settings (use the **Open Hotspot** button on the Home screen or turn it on in Android Settings), or tap **Local AP** where supported.
   - Tap **Start Host** in SecureCall to open the local encrypted server and generate a **QR Code**.
2. **Device B (Joiner)**:
   - Connect Device B's Wi-Fi to Device A's Hotspot (or join the exact same offline Wi-Fi router).
   - Open SecureCall and tap **Scan QR**, **Scan Nearby** (NSD/mDNS), or enter the displayed `IP:Port` manually.
3. **Call or Message**:
   - Open **Contacts** or **Dialer**, select a connected user, grant Microphone permission when prompted, and place an encrypted voice call.

### Method B: Wi-Fi Direct Mode
1. Ensure Wi-Fi is turned on on both devices (no internet required).
2. On the Host device, tap **P2P Group**.
3. On the Joiner device, tap **Discover P2P**, tap the host device from the list, and accept the connection request dialog.

---

## Project Structure

```text
app/src/main/java/com/securecall/offline/
├── MainActivity.kt                  # App entry, auth flow, NavHost, permissions, call overlays
├── audio/VoiceCallEngine.kt         # Full-duplex 16 kHz PCM UDP audio + AEC/NS/AGC + ringtone
├── crypto/SessionCrypto.kt          # ECDH P-256 key exchange + AES-128-GCM encryption
├── data/
│   ├── local/SecureCallDatabase.kt  # Room DB (call history + local nicknames)
│   ├── prefs/UserPreferencesStore.kt# DataStore (account, privacy, audio, language, battery opt)
│   └── repository/SecureCallRepository.kt
├── localization/AppStrings.kt       # Bilingual English & नेपाली strings
├── model/SecureCallModels.kt        # Domain models & state enums
├── network/
│   ├── LocalDiscoveryManager.kt     # NSD/mDNS, Wi-Fi Direct, LocalOnlyHotspot
│   ├── LocalIpUtils.kt              # Hotspot / WLAN IPv4 detection
│   ├── LocalSessionManager.kt       # TCP host/client signaling, reconnect & session wipe
│   └── QrCodeUtils.kt               # Offline ZXing QR generator & CameraX YUV decoder
├── service/CallForegroundService.kt # Foreground service & incoming call notifications
├── ui/
│   ├── components/SecureCallComponents.kt
│   ├── screens/
│   │   ├── OnboardingAuthScreens.kt # Splash, Loading, Create Account, Login
│   │   ├── HomeDashboardScreen.kt   # Home dashboard, Hotspot & Wi-Fi Direct controls
│   │   ├── ContactsAndDialerScreens.kt
│   │   ├── CallOverlays.kt          # Incoming Call, Active Call, QR Scanner
│   │   └── HistoryAndSettingsScreens.kt
│   └── theme/{Color,Theme,Type}.kt  # Dark obsidian, electric blue & neon purple Material 3 theme
└── viewmodel/SecureCallViewModel.kt
```

---

## Building & Publishing the APK (GitHub Actions + Local)

### Local Build Commands
```bash
chmod +x ./gradlew
./gradlew assembleDebug
```
Generated APK path:
`app/build/outputs/apk/debug/app-debug.apk`

Run local JVM unit tests:
```bash
./gradlew :app:testDebugUnitTest --tests "com.securecall.offline.SecureCallJvmTest" --tests "com.securecall.offline.ExampleUnitTest"
```

### Automatic GitHub APK Publishing (No Signing Secrets Required)
The workflow at `.github/workflows/build-apk.yml` uses **JDK 17** and builds `app/build/outputs/apk/debug/app-debug.apk` cleanly on every push:
1. **GitHub Actions Artifact**: Every push to `main`/`master` or manual `workflow_dispatch` uploads `SecureCall-Android-APK`.
2. **Public GitHub Release APK**: Push a version tag to automatically publish a public Release with `app-debug.apk` attached:
   ```bash
   git tag v1.0.0
   git push origin v1.0.0
   ```

---

## Troubleshooting Guide

- **Other device cannot discover the Host automatically**:
  - Some Android hotspots isolate client-to-client mDNS packets. Use **Scan QR** or enter the Host's `IP:Port` shown on the Host QR card (commonly `192.168.43.1:8989` or `192.168.181.1:8989`).
- **Device does not allow automatic Hotspot toggling**:
  - Android restricts third-party apps from toggling the system Portable Hotspot directly. Tap **Open Hotspot** to launch Android's system Hotspot screen and enable it manually, or try **Local AP** / **P2P Group**.
- **Wi-Fi Direct / Nearby discovery asks for permissions**:
  - Android 13+ requires **Nearby Wi-Fi Devices** (`NEARBY_WIFI_DEVICES`), while Android 8–12 requires **Location** (`ACCESS_FINE_LOCATION`) only for Android's Wi-Fi P2P/scan APIs. SecureCall does not upload or share GPS coordinates.
- **No audio during call**:
  - Confirm **Microphone** permission was granted on both devices and neither device is muted. If loudspeaker feedback occurs at close range, toggle **Speaker** off or keep **Mic Noise Suppression** enabled in Settings.
- **APK fails to install ("There was a problem parsing the package" / ZArchiver "Data error")**:
  - When downloading **Actions Artifacts**, GitHub wraps `app-debug.apk` inside `SecureCall-Android-APK.zip`. **Extract `app-debug.apk` to your Download folder first** before tapping to install—opening an APK directly inside ZArchiver without extracting can fail with `Data error` and hand a broken file to Android's package installer. Alternatively, download `app-debug.apk` directly from **GitHub Releases** (no `.zip` wrapper).
  - If upgrading over an older build signed with a different keystore (`com.example` or another debug key), uninstall the previous app before installing the new APK.
