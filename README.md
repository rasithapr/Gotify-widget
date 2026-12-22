# Gotify Scrollable Widget (Android)

An Android home-screen widget app that displays a **scrollable list of your Gotify notifications** with priority color indicators, app names, relative timestamps, dark/light mode support, and background sync.

## Features
- Scrollable `ListView` home-screen widget (resizable horizontally & vertically)
- Priority color bars (High ≥ 8 red, Medium 4–7 orange, Normal/Low blue)
- Resolves Gotify application names via `/application`
- Manual refresh button and settings button directly on the widget header
- Tap any notification row to open your Gotify server
- Periodic background syncing via `WorkManager` (minimum 15-minute Android interval)
- Light & Dark mode aware styling

## Setup Instructions
1. **Unzip** `GotifyWidgetApp.zip`.
2. Open the `GotifyWidgetApp` folder in **Android Studio** (Ladybug or newer recommended).
3. Let Gradle sync (downloads AndroidX, Material 3, WorkManager, OkHttp).
   - If you prefer building from the command line, run `gradle wrapper` or use Android Studio's Gradle JDK 17 to generate the APK (**Build → Build APK(s)**).
4. Install the APK on your Android device (Android 8.0 / API 26+).
5. In your Gotify Web UI, go to **Clients → Create Client** to generate a **Client Token** (do not use an App Token).
6. Open **Gotify Widget**, enter your Server URL (e.g., `https://gotify.example.com` or `http://192.168.1.50:8080`) and Client Token, then tap **Save & Sync Widget**.
7. Long-press your home screen → **Widgets** → add **Gotify Notifications**.

## Notes
- `android:usesCleartextTraffic="true"` is enabled so local HTTP Gotify servers work out of the box. For HTTPS-only setups, you can set it to `false` in `AndroidManifest.xml`.
- For self-signed HTTPS certificates, add a `res/xml/network_security_config.xml` trusting your CA certificate.
- Android restricts `WorkManager` periodic jobs to a minimum interval of 15 minutes; use the widget's refresh icon for instant updates.
