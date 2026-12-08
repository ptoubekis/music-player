# File formats

The app imports and exports playlists and radio stations as UTF-8 JSON files. Both formats are plain enough to write by hand or with a script.

## Playlists

**Playlists → menu → Export playlists** writes every playlist to one file. **Import playlists** reads such a file. If an imported playlist has the same name as an existing one, the app asks whether to import it under a different name.

The file is an array of playlists:

```json
[
  {
    "name": "Road trip",
    "creationTime": 1764000000000,
    "songs": [
      {
        "title": "Song title",
        "artist": "Artist name",
        "duration": 215000,
        "creationTime": 1764000000,
        "lastModifiedTime": 1764000000,
        "type": 1
      },
      {
        "title": "A song I don't have yet",
        "artist": "Another artist",
        "url": "https://example.com/some-page",
        "duration": 184000,
        "notes": "Heard it on the radio",
        "type": 2
      }
    ]
  }
]
```

### Playlist fields

- `name` (string, required): the playlist name. A playlist without it is skipped.
- `creationTime` (number, optional): when the playlist was created, in milliseconds since the Unix epoch.
- `songs` (array, required): the items, in order. A playlist without it is skipped.

### Item fields

- `type` (number): `1` is a local track, matched to a song in the device library. `2` is an external item, shown with its URL and notes and never played by the app. Defaults to `1`. Any other value makes the import fail.
- `title` (string): the track title.
- `artist` (string): the track artist.
- `url` (string): the link for an external item.
- `duration` (number): the duration in milliseconds, or `-1` if unknown.
- `notes` (string): free text.
- `creationTime`, `lastModifiedTime` (number): **seconds** since the Unix epoch. Unlike the playlist's `creationTime`, which is in milliseconds.

All item fields are optional, and fields that are empty or unknown are left out on export. Unknown fields are ignored on import, so newer files can still be read by older versions.

**Matching local tracks.** The file doesn't store device-specific media ids. After an import, each local item is matched by artist and title to a song in this device's library. If no song matches, the item is shown as missing from the device and kept in the playlist, so it will match once the track is added.

## Radio stations

**Radio → menu → Export radio stations** writes `radio_stations.json`. **Import radio stations** reads a file in the same format.

```json
[
  { "name": "My favourite station", "uri": "https://stream.example.com/live.mp3" },
  { "name": "Another station", "uri": "https://example.org/stream.aac" }
]
```

Both fields are required:

- `name` (string): the station name shown in the list.
- `uri` (string): the stream URL. It must point to the audio stream itself (for example MP3, AAC or Ogg over HTTP), not to a web page or a `.pls` or `.m3u` playlist file. HLS (`.m3u8`) streams aren't supported, because the app doesn't include ExoPlayer's HLS module.

If any entry is missing a field, the whole import fails with "Invalid file format".
