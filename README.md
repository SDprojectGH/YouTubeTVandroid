# YouTubeTVandroid

Android TV 8+ app with YouTube IFrame playback, remote controls, local-network phone link submission and Google device OAuth for YouTube account data.

## Build
GitHub Actions → Build Android TV APK → Run workflow. Download the YouTubeTV-debug artifact. Or install JDK 17, Android SDK 35 and Gradle 8.9, then run `gradle :app:assembleDebug`.

## Google authorization
Create a Google Cloud project, enable YouTube Data API v3 and configure the OAuth consent screen. Create an OAuth client of type **TVs and Limited Input devices**. Add your Google account as a test user if the consent screen is in testing mode. For GitHub Actions, add repository Actions secrets `YT_CLIENT_ID` and `YT_CLIENT_SECRET`. For local builds, put `youtube.clientId=...` and `youtube.clientSecret=...` in local.properties (not committed). Do not publish APKs containing credentials. The app requests youtube.readonly and shows the channel name after authorization. Google may require verification for distribution.

## Phone pairing
Open Send video from phone on the TV. Scan the QR on a phone on the same local network, paste a YouTube URL and submit. The temporary HTTP listener is available only while the pairing screen is open; use on a trusted network. Client isolation or firewalls can prevent access.

## Playback
Left/right seek 10 seconds, OK toggles playback. Back returns home. Uses the official embedded IFrame API, not extracted streams. Embedding restrictions, age gates, ads and device WebView support may affect playback. OAuth authorizes Data API access; it does NOT sign the embedded player into the YouTube website or guarantee access to private, age-restricted or members-only playback. Full signed-in playback inside this custom app is not implemented. Test on the target TV; no device testing has been performed.
