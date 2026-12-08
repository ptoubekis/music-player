# Music Player

An offline music player for Android that plays the audio files on your device and internet radio streams. It has no ads or tracking.

<p align="center">
  <img src="docs/screenshots/01-library-albums.png" width="19%" alt="Albums">
  <img src="docs/screenshots/02-now-playing.png" width="19%" alt="Now playing">
  <img src="docs/screenshots/03-queue.png" width="19%" alt="Queue">
  <img src="docs/screenshots/04-playlist.png" width="19%" alt="Playlist">
  <img src="docs/screenshots/05-radio.png" width="19%" alt="Radio">
</p>

## Features

**Library**

- Browse your music by **albums** and **artists**.
- View the **track details** for any song.
- **Search** across your library and your playlists.

**Playback**

- Background playback with a media notification, lock-screen controls, and headset and Bluetooth buttons.
- Shuffle, repeat one or all, and skip back or forward 5 seconds.
- **Now playing** screen whose colors follow the album art.
- An editable **queue**, that is restored when you reopen the app.

**Playlists**

- Create, rename, delete and reorder playlists, and move or copy items between them.
- **External items**: besides local tracks, a playlist can hold entries for songs you don't have on the device, with a title, artist, URL, duration and notes. You can open an item's URL, or search for it on YouTube in your browser or the YouTube app.
- **Import and export** playlists as JSON, for backups or to move them to another device. Local tracks are matched again by artist and title on the new device.

**Radio**

- Keep a list of internet radio stream URLs and play them through the same player and queue.
- Import and export the radio station list as JSON.

**Look**

- Material 3 design with light, dark and system themes.
- Phone layouts in portrait and landscape.

## Requirements

- Android 7.0 (API 24) or newer.
- Music files that Android's media library has indexed. The app reads from MediaStore and doesn't scan folders itself.

## Permissions

- **Read audio files** (`READ_MEDIA_AUDIO` on Android 13+, `READ_EXTERNAL_STORAGE` on Android 12 and older): to list and play the audio files on your device. Only audio is requested, not photos or other files.
- **Notifications** (`POST_NOTIFICATIONS`, Android 13+): to show the playback notification with its controls.
- **Foreground service** (`FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`): to keep playing when the app is in the background.
- **Internet** (`INTERNET`): only to play the radio streams you add. The app doesn't contact any server of its own.

Playlist and radio import and export use Android's file picker, so they need no storage permission: the app can only read or write the files you choose.

## Privacy

The app collects no data. It has no analytics, crash reporting, ads or accounts. Playlists, radio stations, the queue and settings are stored only on your device. The app connects to the internet only to stream radio stations you added, and opening a URL or a YouTube search hands the link to another app of your choice.

## Building from source

You need **JDK 17** or newer and the **Android SDK** (Android Studio installs both). The Gradle wrapper downloads the right Gradle version.

```bash
git clone <repository-url>
cd <repository-folder>
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/`. To install it on a connected device, run `./gradlew installDebug`.

If Gradle can't find the SDK, set `ANDROID_HOME`, or create a `local.properties` file containing `sdk.dir=/path/to/Android/Sdk`. Android Studio creates that file for you. It is gitignored.

Other useful tasks:

```bash
./gradlew testDebugUnitTest   # JVM unit tests
./gradlew lint                # Android Lint; the report is in app/build/reports/
./gradlew assembleRelease     # minified release build (unsigned unless you add a signing config)
```

## Project documentation

- [Architecture](docs/ARCHITECTURE.md): how the app is organized, for anyone reading or changing the code.
- [File formats](docs/FILE_FORMATS.md): the JSON format of exported playlists and radio stations.
- [Changelog](CHANGELOG.md)
- [Contributing](CONTRIBUTING.md)

## Contributing

Bug reports, ideas and pull requests are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) first.

## License

Copyright (C) 2026 Panagiotis Toubekis

Music Player is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version. See [LICENSE](LICENSE).

The libraries it uses (AndroidX, Media3, Material Components, Coil) and the Material Symbols icons are under the Apache License 2.0.
