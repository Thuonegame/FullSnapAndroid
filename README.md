# FullSnapAndroid

Android starter app for inspecting requests made inside its **embedded WebView**.

## Current capabilities
- Dark Android interface with URL navigation.
- Optional recording of WebView request URL, method, timestamp, and non-sensitive request headers.
- Cookie and authorization headers are deliberately omitted.
- Export records as JSON to the app-specific external files directory.
- GitHub Actions builds a debug APK on every push to `main`.

## Important scope and limitations
This build does **not** capture traffic from every installed Android app. It does not install a VPN capture service, decrypt HTTPS, bypass certificate pinning, or collect passwords, cookies, session tokens, or authorization secrets. HTTPS payloads remain encrypted. Request metadata is limited to requests routed through this app's embedded WebView; response bodies are not recorded.

A device-wide VPN packet monitor would require a separately reviewed, user-consented VPN implementation and still could not read ordinary HTTPS content. Do not use network inspection to collect other people's credentials or private data.

## Build
GitHub Actions runs `gradle assembleDebug` with JDK 17, Gradle 8.9, and Android SDK 35. Open the repository's **Actions** tab, select the latest successful **Build FullSnap APK** run, then download the `FullSnap-debug-apk` artifact.

## Package
- Application ID: `com.thu.fullsnap`
- Minimum Android: 7.0 (API 24)
- Target SDK: 35
