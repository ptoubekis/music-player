# Architecture

This note gives a map of the code for anyone reading or changing it. The code itself and its doc comments hold the details.

The app is a single-module Android app written in a mix of Java and Kotlin. It uses Views (XML layouts, with views looked up through `findViewById`), not Jetpack Compose.

## Layers

![Layers: UI, ViewModels, repositories and PlaybackController, data sources and player](images/layers.svg)

<details>
<summary>Text version</summary>

```
 UI (fragments, adapters, dialogs)            ui/
        │  observes LiveData, calls methods
        ▼
 ViewModels                                   viewmodels/
        │
        ▼
 Repositories             PlaybackController  repositories/, playback/
   │         │                  │
   ▼         ▼                  ▼  MediaController (Media3)
 MediaStore  Room DB, files   MyMediaSessionService ─► ExoPlayer
                                                      media3/
```

</details>

- **Fragments** observe `LiveData` from ViewModels and send user actions back to them. They hold no data that must outlive a configuration change.
- **ViewModels** turn repository data into UI state. They run their work in coroutines or on background threads, and report one-time results (errors, "playlist saved") as events.
- **Repositories** own the data sources. Most are app-scoped singletons.
- **`PlaybackController`** is the only path from the UI to the player.

## Packages

All of these are under `app/src/main/java/<package>/`.

- *(root)*: `MusicApplication`, `AppContainer` (dependency container), and small utilities: search normalization, YouTube query building, colors, dispatchers.
- `data/`: plain data classes (`Song`, `Album`, `Artist`, `PlaylistItem`, `RadioStation`, and so on), the Room database (`AppDatabase`, `dao/`, `entities/`), converters between them, and `SongMatcher`, which finds library songs for playlist items.
- `repositories/`: data access. See the next section.
- `playback/`: the `PlaybackController` interface the UI depends on.
- `media3/`: the Media3 implementation: `MyMediaSessionService`, `Media3PlaybackController`, `WrapAroundPlayer` (skips from the last item to the first), and the media button receiver.
- `viewmodels/`: one ViewModel per feature area, with their factories.
- `ui/`: activity, fragments, adapters, dialogs and small view helpers.
- `validation/`: form field validators (required fields, URLs).

## Dependencies

There is no DI framework. `AppContainer`, created in `MusicApplication.onCreate`, holds the app-scoped objects. Each object is created lazily on first use:

- `SettingsRepository`: theme and UI preferences in `SharedPreferences`.
- `MediaStoreRepository`: queries Android's MediaStore for songs and albums.
- `LibraryRepository`: the library (albums and songs) loaded from MediaStore, kept in memory and ordered by the most recently played albums.
- `PlaylistRepository`: playlists and their items in Room.
- `PlaylistImportExportRepository`: reads and writes the playlist JSON files.
- `RadioRepository`: the radio station list, stored as a JSON file in the app's private storage, plus its import and export.
- `PlaybackController` (`Media3PlaybackController`).

`QueueRepository` saves and restores the queue in the app's private storage. The playback service uses it.

ViewModels get these through `AppContainer.from(context)` in their factories (`FACTORY` companions, plus `ViewModelExtras` for Kotlin ViewModels). That keeps them easy to build with fakes in unit tests.

## Storage

- **Songs, albums, artists**: read from MediaStore only. The app never modifies audio files.
- **Playlists and playlist items**: room database (`playlists`, `playlist_items`).
- **Radio stations**: jSON file in the app's files directory.
- **Queue and playback position**: file in the app's files directory, written atomically.
- **Settings**: `SharedPreferences`.

A playlist item is either **local**, a track that is matched to a library song, or **external**, an entry with a title, artist, URL, duration and notes that is never played by the app. Local items are matched to songs by `SongMatcher` each time they are shown or played. A track that has been removed from the device is therefore shown as missing instead of breaking the playlist.

## Playback

![Playback: UI to PlaybackController to MyMediaSessionService, MediaSession, WrapAroundPlayer and ExoPlayer](images/playback.svg)

<details>
<summary>Text version</summary>

```
 UI ─► PlaybackController (Media3PlaybackController, app process)
            │ MediaController
            ▼
       MyMediaSessionService ─► MediaSession ─► WrapAroundPlayer ─► ExoPlayer
            │
            ├─ media notification (DefaultMediaNotificationProvider)
            └─ QueueRepository (saves and restores the queue)
```

</details>

- `MyMediaSessionService` is a Media3 `MediaSessionService`. It owns the player and the session and shows the media notification. It's exported so that system UI, Bluetooth devices and other controllers can connect.
- `Media3PlaybackController` follows the process lifecycle: it connects a `MediaController` when the app comes to the foreground and releases it in the background. Commands issued before the connection is ready are held, and dropped after a timeout.
- The service restores the saved queue when it starts. Media buttons that arrive while it isn't running go through `MyMediaButtonReceiver`. The receiver restarts the service only if the saved queue has a local song that can be played, because a service started in the foreground must start playback.
- Radio stations are added to the same queue as stream URLs.

## Navigation and UI structure

There are two navigation graphs:

- **Outer graph** (`nav_graph.xml`, hosted by `MainActivity`): `MainFragment` and the full-screen destinations opened from it, which are the now-playing and queue screen, track details, the external item form, the radio station editor and settings.
- **Inner graph** (`nav_graph_main.xml`, hosted inside `MainFragment`): the library (a view pager with Albums, Artists, Playlists and Radio), search and its result pages, the playlist viewer, and the artist and album pages.

`MainFragment` also holds the app bar and the bottom sheet with the playback controls. `OuterNavigation` helps inner-graph fragments open outer-graph destinations. `ActionModeHost` and `AppBarHost` let child fragments use the shared toolbar and selection mode.

Landscape layouts (`layout-land/`) replace the library tabs with a navigation rail and lay out the album and track detail screens side by side.

## Tests

JVM unit tests are in `app/src/test/`. They cover the ViewModels, the session service and media button receiver (with Mockito), the repositories, data conversion, song matching and search. Run them with `./gradlew testDebugUnitTest`. There are no instrumented tests.
