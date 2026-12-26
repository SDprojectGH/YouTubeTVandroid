# YouTubeTVandroid

Android TV 8+ app with YouTube IFrame playback, remote controls, local-network phone link submission and Google device OAuth for YouTube account data.

## Build
GitHub Actions builds and publishes a signed APK in Releases on every push to main, after signing secrets are configured. See Signing and updates below. Or install JDK 17, Android SDK 35 and Gradle 8.9, then run `gradle :app:assembleDebug`.

## Google authorization
Create a Google Cloud project, enable YouTube Data API v3 and configure the OAuth consent screen. Create an OAuth client of type **TVs and Limited Input devices**. Add your Google account as a test user if the consent screen is in testing mode. For GitHub Actions, add repository Actions secrets `YT_CLIENT_ID` and `YT_CLIENT_SECRET`. For local builds, put `youtube.clientId=...` and `youtube.clientSecret=...` in local.properties (not committed). OAuth client credentials embedded in an APK can be extracted; do not treat them as confidential. Do not use a confidential server client. The app requests youtube.readonly and shows the channel name after authorization. Google may require verification for distribution.

## Phone pairing
Open Send video from phone on the TV. Scan the QR on a phone on the same local network, paste a YouTube URL and submit. The temporary HTTP listener is available only while the pairing screen is open; use on a trusted network. Client isolation or firewalls can prevent access.

## Playback
Left/right seek 10 seconds, OK toggles playback. Back returns home. Uses the official embedded IFrame API, not extracted streams. Embedding restrictions, age gates, ads and device WebView support may affect playback. OAuth authorizes Data API access; it does NOT sign the embedded player into the YouTube website or guarantee access to private, age-restricted or members-only playback. Full signed-in playback inside this custom app is not implemented. Test on the target TV; no device testing has been performed.

## Signing and updates

One-time setup on Windows (JDK 17 keytool on PATH):
1. Run `powershell -ExecutionPolicy Bypass -File .\\setup-signing.ps1` from the repository folder. Keep the generated JKS and password backed up securely. The script copies the base64 keystore to the clipboard.
2. In GitHub Settings → Secrets and variables → Actions, create repository secrets: `ANDROID_KEYSTORE_B64` (clipboard), `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_PASSWORD` (same password), and `ANDROID_KEY_ALIAS` (youtubetv).
3. Run the workflow manually or push to main. Releases contains YouTubeTV.apk. Every subsequent build uses the same keystore and a monotonically increasing versionCode (workflow run number + 1). Do not regenerate the key. Verify the SHA-256 certificate fingerprint in the Actions signature verification log.
4. Install the release APK on the TV. A previously installed debug APK has a different signature: uninstall it once before installing the first release (this deletes app data).
5. In the app, select Check for updates. This private repository requires a fine-grained GitHub token with Contents: read access to this repository; enter it at each check. It is not stored. The app checks the latest release, downloads the APK and verifies package name, version and signing certificate against the installed app before launching Android's installer. Enable install from this app if prompted. Android requires user confirmation; if permission was just enabled, check again.

Never commit the keystore, passwords, or tokens. Release publishing requires Actions write permission for repository contents. OAuth secrets are optional for playback but required for Google login.
