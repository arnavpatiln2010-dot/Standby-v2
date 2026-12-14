# StandBy Android

Premium dark-mode standby dashboard built with Kotlin and Jetpack Compose.

## Included
- Matte-black interface with silver and restrained emerald accents.
- User-provided StandBy clock/music logo as the launcher icon.
- Independent left music pages and right clock / stopwatch / lap-history pages.
- Corner controls and page pills for switching pages.
- Long-press the header to open settings.
- 12/24-hour clock, seconds toggle, and four clock presentations.
- Stopwatch start, pause, reset, and lap capture.
- Immersive full-screen mode and keep-screen-on behavior.
- Responsive layout for phones and tablets.

## Spotify limitation
The Spotify page currently opens the installed Spotify app (or Spotify web if the app is not installed). It does **not** yet provide Spotify OAuth, in-app playlist browsing, or playback controls inside StandBy. Those require a separately configured Spotify Developer application and a completed authorization/API integration. Do not put a Spotify client secret in this repository.

## Build
Push the repository to the `main` branch or run the existing **StandBy Android APK Builder** GitHub Actions workflow manually. Download `app-debug.apk` from the workflow artifact.
