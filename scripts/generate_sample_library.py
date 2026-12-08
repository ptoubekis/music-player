#!/usr/bin/env python3
"""Generate a fake music library for screenshots and manual testing.

Every artist, album, track, playlist and radio station is made up, and the cover art is
drawn by this script, so screenshots don't show copyrighted art or anyone's real library.

Output (under --out, default ./sample-library):
  Music/Sample Library/<Artist>/<Album>/NN - <Title>.mp3
      Tagged MP3s (title, artist, album artist, album, track and disc number, year,
      genre) with the cover embedded. Silent by default; --audible makes quiet tones.
  covers/
      The cover images, for reference. They are kept out of Music/ so that they don't
      show up in the device's photo gallery.
  import/playlists.json, import/radio_stations.json
      Files to import in the app (Playlists and Radio menus), in the format described in
      docs/FILE_FORMATS.md. The radio URLs point to example.com and don't play.

Requires Python 3.8+, Pillow (pip install Pillow) and ffmpeg with libmp3lame.
The output is the same on every run for the same --seed.
"""

import argparse
import json
import math
import random
import re
import shutil
import subprocess
import sys
from pathlib import Path

try:
    from PIL import Image, ImageDraw, ImageFilter, ImageFont
except ImportError:
    sys.exit("Pillow is required: pip install Pillow")

COVER_SIZE = 800

# (artist, [(album, year, genre, track count, discs, (hue1, hue2), cover style)])
# Hues are in degrees. Styles are drawn by the functions in COVER_STYLES.
LIBRARY = [
    ("Juniper Static", [
        ("Paper Satellites", 2019, "Indie Pop", 10, 1, (200, 320), "orbits"),
        ("Low Orbit Lullabies", 2021, "Indie Pop", 8, 1, (260, 190), "sun"),
        ("Signal & Noise", 2024, "Indie Pop", 11, 1, (330, 40), "stripes"),
    ]),
    ("Okra Moon", [
        ("Sunday Tangerine", 2018, "Funk", 9, 1, (25, 50), "sun"),
        ("Brass Tacks", 2022, "Funk", 10, 1, (45, 0), "blocks"),
    ]),
    ("Halden & the Tidewater", [
        ("Saltwater Hymns", 2017, "Folk", 9, 1, (185, 210), "waves"),
        ("The Long Way North", 2023, "Folk", 14, 2, (215, 160), "mountains"),
    ]),
    ("Lumen Atlas", [
        ("Cartography", 2020, "Electronic", 8, 1, (160, 280), "grid"),
        ("Night Bus Theory", 2022, "Electronic", 10, 1, (290, 210), "orbits"),
    ]),
    ("Nadia Ferrow", [
        ("Glass Garden", 2021, "Jazz", 8, 1, (165, 140), "blocks"),
        ("Late Bloom", 2025, "Jazz", 7, 1, (345, 300), "waves"),
    ]),
    ("Coral Ministry", [
        ("Neon Psalms", 2016, "Rock", 11, 1, (310, 180), "stripes"),
        ("Heatwave Static", 2019, "Rock", 9, 1, (5, 30), "grid"),
    ]),
    ("Kestrel Avenue", [
        ("Postcards from Nowhere", 2024, "Alternative", 10, 1, (60, 15), "mountains"),
        ("Small Hours", 2020, "Alternative", 6, 1, (235, 265), "vinyl"),
    ]),
]

# Shuffled and dealt to the albums. Lengths vary so that truncation can be checked.
TITLES = [
    "Paper Lanterns", "Slow Motion Rain", "Glasshouse", "North of Nowhere", "Copper Sky",
    "Halfway Home", "The Quiet Part", "Saltwater", "Neon Weather", "Afterglow",
    "Small Victories", "Undertow", "Postcard", "Hollow Bones", "Satellite Hearts",
    "Driftwood", "Static on the Radio", "Marigold", "Open Windows", "Last Ferry Out",
    "Kites", "Low Tide", "Everything Moves Slower in the Summer", "Fault Lines",
    "Weightless", "Blue Hour", "Tin Roof Rhythm", "Northern Lights, Southern Heat",
    "Echo Chamber", "Wildflower", "Lighthouse Keeper", "Tangerine Dream Machine",
    "Second Story Window", "Snowglobe", "Morning Commute", "Gravity Games", "Brass & Bones",
    "The Long Goodbye", "Cardboard Castles", "Rooftop Telescope", "Ferris Wheel",
    "Seven Bridges", "Quiet Riot of the Heart", "Honey and Smoke", "Night Swim",
    "Overpass", "Ghost Towns", "Daylight Savings", "Orbit", "Carousel",
    "Maps Without Borders", "Sleepwalker", "Corner Store Philosophy", "Monsoon",
    "Velvet Thunder", "Parallel Lines", "Stargazer", "Old Habits", "Coastline",
    "Fever Dream", "Rust", "The Space Between Stations", "Ember", "Lullaby for Insomniacs",
    "Polaroid", "Pocket Full of Pebbles", "Highway Hymn", "Shallow Water", "Citrus",
    "Signal Fire", "Downstream", "Window Seat", "Moth to a Streetlight", "Thaw",
    "Coffee at Midnight", "Paperweight", "Electric Fields", "Homecoming", "Riverbed",
    "Hourglass", "Slow Burn", "Distant Relatives", "Glow in the Dark", "Inkwell",
    "If the Ocean Had a Phone Number", "Undercurrent", "Wanderlust", "Pale Fire",
    "Sundial", "Blackout Poetry", "Tidal", "Fireflies", "Cold Brew", "Hummingbird",
    "Thunderclap", "Lost and Found", "Vertigo", "Mosaic", "Gold Rush", "Haze",
    "Sweater Weather Forecast", "Waiting Room", "Cartwheel", "Silver Lining", "Overture",
    "Interlude", "Dust Jacket", "Morse Code", "Skyline", "Heartland", "Tremolo",
    "The Night the Lights Went Soft", "Avalanche", "Daydreamer", "Monochrome",
    "Breadcrumbs", "Palisade", "Undone", "Feather", "Junction", "Basement Tapes",
    "Rewind", "Lemonade Stand", "Prism", "Wolf Moon", "Harbor Lights", "Shortwave",
    "Golden Hour", "Bonfire", "Crosswind", "A Very Long Song Title for Testing How Lists Truncate Text",
    "Slipstream", "Tumbleweed", "Calico", "Starboard", "Encore",
]

PLAYLIST_EXTERNAL = [
    ("Velvet Undertow", "The Marrow Sisters", 248000, "Heard it in a café, need to find the album."),
    ("Midnight Cartographer", "Ossian Vale", 301000, ""),
    ("Lemon Tree Static", "Pocket Orchestra", 196000, "Live version is better."),
    ("Harbour of Small Lights", "Elin Mardsen", 274000, "From the film soundtrack."),
    ("Run, Little River", "Copperfield Union", 222000, ""),
    ("Glass Elevator", "Vanta Bloom", 239000, "Recommended by a friend."),
]

RADIO_STATIONS = [
    "Lighthouse FM", "Midnight Jazz Lounge", "Coastal Indie Radio",
    "Retro Funk 24/7", "Deep Focus Ambient", "Morning Folk Hour",
]

BASE_TIME = 1759276800000  # 2025-10-01 00:00 UTC, in milliseconds


# ---------------------------------------------------------------- covers

def hsv(hue, sat=0.85, val=0.9):
    """An RGB tuple from a hue in degrees and saturation and value in 0..1."""
    h = (hue % 360) / 60
    c = val * sat
    x = c * (1 - abs(h % 2 - 1))
    m = val - c
    r, g, b = [(c, x, 0), (x, c, 0), (0, c, x), (0, x, c), (x, 0, c), (c, 0, x)][int(h) % 6]
    return tuple(round((v + m) * 255) for v in (r, g, b))


def gradient(c1, c2, size=COVER_SIZE, angle=45):
    """A linear gradient from c1 to c2 at the given angle."""
    img = Image.new("RGB", (size, size))
    px = img.load()
    a = math.radians(angle)
    dx, dy = math.cos(a), math.sin(a)
    span = abs(dx) * size + abs(dy) * size
    offset = min(0, dx * size) + min(0, dy * size)
    for y in range(size):
        for x in range(size):
            t = ((x * dx + y * dy) - offset) / span
            px[x, y] = tuple(round(c1[i] + (c2[i] - c1[i]) * t) for i in range(3))
    return img


def style_sun(img, rnd, c1, c2):
    d = ImageDraw.Draw(img)
    s = img.size[0]
    r = rnd.randint(s // 5, s // 3)
    cx, cy = rnd.randint(s // 3, 2 * s // 3), rnd.randint(s // 4, s // 2)
    d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=hsv(rnd.randint(30, 60), 0.7, 1.0))
    horizon = cy + r // 2
    d.rectangle((0, horizon, s, s), fill=tuple(v // 3 for v in c2))
    for i in range(6):
        y = horizon + 20 + i * i * 10
        d.line((0, y, s, y), fill=c1, width=3)


def style_stripes(img, rnd, c1, c2):
    d = ImageDraw.Draw(img)
    s = img.size[0]
    w = rnd.randint(40, 90)
    for i in range(-s, 2 * s, w * 2):
        d.polygon([(i, 0), (i + w, 0), (i + w - s, s), (i - s, s)], fill=c1 + (0,))
    box = (s // 8, s // 8, 7 * s // 8, 7 * s // 8)
    if rnd.random() < 0.5:
        d.rectangle(box, outline=(255, 255, 255), width=8)
    else:
        d.ellipse(box, outline=(255, 255, 255), width=8)


def style_orbits(img, rnd, c1, c2):
    d = ImageDraw.Draw(img)
    s = img.size[0]
    cx, cy = s // 2, s // 2
    for i in range(7, 0, -1):
        r = i * s // 15
        d.ellipse((cx - r, cy - r, cx + r, cy + r), outline=(255, 255, 255), width=2)
        a = rnd.random() * 2 * math.pi
        px, py = cx + r * math.cos(a), cy + r * math.sin(a)
        pr = rnd.randint(8, 22)
        d.ellipse((px - pr, py - pr, px + pr, py + pr), fill=hsv(rnd.randint(0, 359), 0.6, 1.0))
    d.ellipse((cx - 40, cy - 40, cx + 40, cy + 40), fill=(255, 240, 200))


def style_waves(img, rnd, c1, c2):
    d = ImageDraw.Draw(img)
    s = img.size[0]
    for i in range(9):
        base = s * (i + 2) / 11
        amp = rnd.randint(15, 45)
        freq = rnd.uniform(1.5, 3.5)
        phase = rnd.random() * 6
        pts = [(x, base + amp * math.sin(freq * 2 * math.pi * x / s + phase)) for x in range(0, s + 10, 10)]
        shade = tuple(round(v * (1 - i / 14)) for v in c2)
        d.polygon(pts + [(s, s), (0, s)], fill=shade)


def style_blocks(img, rnd, c1, c2, hues):
    d = ImageDraw.Draw(img)
    s = img.size[0]
    for _ in range(14):
        x, y = rnd.randint(-100, s), rnd.randint(-100, s)
        w, h = rnd.randint(80, 320), rnd.randint(80, 320)
        hue = rnd.choice(hues) + rnd.randint(-25, 25)
        fill = rnd.choice([hsv(hue, 0.75, 0.95), hsv(hue, 0.5, 0.6), (245, 240, 230)])
        d.rectangle((x, y, x + w, y + h), fill=fill)


def style_vinyl(img, rnd, c1, c2):
    d = ImageDraw.Draw(img)
    s = img.size[0]
    cx, cy, r = s * 0.58, s * 0.42, s * 0.36
    d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=(20, 20, 24))
    for i in range(12, 34):
        g = i * s / 100
        d.ellipse((cx - g, cy - g, cx + g, cy + g), outline=(45, 45, 52), width=1)
    lr = s * 0.11
    d.ellipse((cx - lr, cy - lr, cx + lr, cy + lr), fill=c1)
    d.ellipse((cx - 8, cy - 8, cx + 8, cy + 8), fill=(20, 20, 24))


def style_grid(img, rnd, c1, c2):
    d = ImageDraw.Draw(img)
    s = img.size[0]
    n = rnd.choice([8, 10, 12])
    step = s / n
    for i in range(n):
        for j in range(n):
            r = step * rnd.uniform(0.1, 0.42)
            cx, cy = (i + 0.5) * step, (j + 0.5) * step
            d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=(255, 255, 255) if rnd.random() < 0.8 else c2)


def style_mountains(img, rnd, c1, c2):
    d = ImageDraw.Draw(img)
    s = img.size[0]
    for layer in range(4):
        base = s * (0.45 + layer * 0.13)
        pts, x = [(0, s)], 0
        while x <= s:
            pts.append((x, base - rnd.randint(0, 160 - layer * 30)))
            x += rnd.randint(60, 160)
        pts += [(s, base), (s, s)]
        shade = tuple(round(v * (0.85 - layer * 0.18)) for v in c2)
        d.polygon(pts, fill=shade)


COVER_STYLES = {
    "sun": style_sun, "stripes": style_stripes, "orbits": style_orbits, "waves": style_waves,
    "blocks": style_blocks, "grid": style_grid, "vinyl": style_vinyl, "mountains": style_mountains,
}

FONT_CANDIDATES = [
    "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
    "/usr/share/fonts/TTF/DejaVuSans-Bold.ttf",
    "/Library/Fonts/Arial Bold.ttf",
    "C:/Windows/Fonts/arialbd.ttf",
]


def load_font(size):
    for path in FONT_CANDIDATES:
        if Path(path).exists():
            return ImageFont.truetype(path, size)
    try:
        return ImageFont.load_default(size=size)  # Pillow 10.1+
    except TypeError:
        return ImageFont.load_default()


def draw_cover(path, artist, album, hues, style, rnd):
    c1, c2 = hsv(hues[0]), hsv(hues[1], 0.9, 0.75)
    img = gradient(c1, c2, angle=rnd.choice([30, 60, 90, 120, 135]))
    if style == "blocks":
        style_blocks(img, rnd, c1, c2, hues)
    else:
        COVER_STYLES[style](img, rnd, c1, c2)
    img = img.filter(ImageFilter.GaussianBlur(0.6))
    d = ImageDraw.Draw(img)
    s = img.size[0]
    # Title and artist on a translucent band at the bottom
    band = Image.new("RGBA", img.size, (0, 0, 0, 0))
    ImageDraw.Draw(band).rectangle((0, s - 150, s, s), fill=(0, 0, 0, 110))
    img = Image.alpha_composite(img.convert("RGBA"), band).convert("RGB")
    d = ImageDraw.Draw(img)
    d.text((40, s - 128), album.upper(), font=load_font(44), fill=(255, 255, 255))
    d.text((40, s - 66), artist, font=load_font(30), fill=(235, 235, 235))
    img.save(path, "JPEG", quality=88)


# ---------------------------------------------------------------- audio

def safe_name(s):
    return re.sub(r'[\\/:*?"<>|]', "_", s).strip(" .")


def make_track(path, cover, tags, duration_s, audible, freq):
    if audible:
        src = f"sine=frequency={freq}:sample_rate=22050:duration={duration_s}"
        audio = ["-filter:a", "volume=0.05", "-ac", "1", "-b:a", "32k"]
    else:
        src = f"anullsrc=r=8000:cl=mono"
        audio = ["-t", str(duration_s), "-b:a", "8k"]
    cmd = ["ffmpeg", "-y", "-loglevel", "error", "-f", "lavfi", "-i", src, "-i", str(cover),
           "-map", "0:a", "-map", "1:v", "-c:a", "libmp3lame", *audio, "-c:v", "copy",
           "-id3v2_version", "3", "-disposition:v", "attached_pic",
           "-metadata:s:v", "title=Album cover", "-metadata:s:v", "comment=Cover (front)"]
    for k, v in tags.items():
        cmd += ["-metadata", f"{k}={v}"]
    cmd.append(str(path))
    subprocess.run(cmd, check=True)


# ---------------------------------------------------------------- main

def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--out", type=Path, default=Path("sample-library"), help="output folder (default: ./sample-library)")
    ap.add_argument("--audible", action="store_true", help="quiet sine tones instead of silence (bigger files)")
    ap.add_argument("--seed", type=int, default=7, help="random seed for durations, covers and titles")
    ap.add_argument("--force", action="store_true", help="replace an existing output folder")
    args = ap.parse_args()

    if shutil.which("ffmpeg") is None:
        sys.exit("ffmpeg was not found on PATH")
    out = args.out.resolve()
    if out.exists() and any(out.iterdir()):
        if not args.force:
            sys.exit(f"{out} is not empty. Use --force to replace it.")
        if not (out / "Music" / "Sample Library").is_dir():
            sys.exit(f"{out} doesn't look like a sample library; not deleting it.")
        shutil.rmtree(out)

    rnd = random.Random(args.seed)
    titles = TITLES[:]
    rnd.shuffle(titles)
    music_root = out / "Music" / "Sample Library"
    covers_dir = out / "covers"
    import_dir = out / "import"
    for d in (music_root, covers_dir, import_dir):
        d.mkdir(parents=True, exist_ok=True)

    tracks = []  # (title, artist, duration_ms)
    title_iter = iter(titles)
    album_count = sum(len(albums) for _, albums in LIBRARY)
    done = 0
    for artist, albums in LIBRARY:
        for album, year, genre, count, discs, hues, style in albums:
            done += 1
            print(f"[{done}/{album_count}] {artist} — {album}", flush=True)
            cover = covers_dir / f"{safe_name(artist)} - {safe_name(album)}.jpg"
            draw_cover(cover, artist, album, hues, style, random.Random(f"{args.seed}{album}"))
            album_dir = music_root / safe_name(artist) / safe_name(album)
            album_dir.mkdir(parents=True, exist_ok=True)
            per_disc = math.ceil(count / discs)
            for i in range(count):
                disc, number = i // per_disc + 1, i % per_disc + 1
                disc_total = min(per_disc, count - (disc - 1) * per_disc)
                title = next(title_iter, None) or f"Untitled {i + 1}"
                # Mostly 2:30–5:00, with an occasional short interlude
                duration = rnd.randint(40, 75) if rnd.random() < 0.08 else rnd.randint(150, 300)
                prefix = f"{disc}-{number:02d}" if discs > 1 else f"{number:02d}"
                path = album_dir / f"{prefix} - {safe_name(title)}.mp3"
                tags = {
                    "title": title, "artist": artist, "album_artist": artist, "album": album,
                    "track": f"{number}/{disc_total}", "date": year, "genre": genre,
                }
                if discs > 1:
                    tags["disc"] = f"{disc}/{discs}"
                make_track(path, cover, tags, duration, args.audible, 220 + 20 * (i % 12))
                tracks.append((title, artist, duration * 1000))

    write_playlists(import_dir / "playlists.json", tracks, rnd)
    write_radio(import_dir / "radio_stations.json")
    print_next_steps(out, len(tracks))


def local_item(title, artist, duration, t):
    return {"title": title, "artist": artist, "duration": duration,
            "creationTime": t, "lastModifiedTime": t, "type": 1}


def external_item(entry, t):
    title, artist, duration, notes = entry
    item = {"title": title, "artist": artist,
            "url": "https://example.com/music/" + re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-"),
            "duration": duration, "creationTime": t, "lastModifiedTime": t, "type": 2}
    if notes:
        item["notes"] = notes
    return item


def write_playlists(path, tracks, rnd):
    day = 86400000
    def pick(n):
        return rnd.sample(tracks, n)
    def make(name, offset_days, local, external):
        t = BASE_TIME + offset_days * day
        # Playlist times are in milliseconds, item times in seconds (see docs/FILE_FORMATS.md)
        songs = [local_item(*s, (t + i * 60000) // 1000) for i, s in enumerate(local)]
        for e in external:
            songs.insert(rnd.randint(1, len(songs)) if songs else 0, external_item(e, t // 1000))
        return {"name": name, "creationTime": t, "songs": songs}
    playlists = [
        make("Road Trip", 0, pick(14), PLAYLIST_EXTERNAL[:2]),
        make("Focus", 9, pick(9), []),
        make("Sunday Morning", 21, pick(7), PLAYLIST_EXTERNAL[2:5]),
        make("Songs to Find", 35, [], PLAYLIST_EXTERNAL),
        make("Workout", 48, pick(12), []),
    ]
    path.write_text(json.dumps(playlists, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def write_radio(path):
    stations = [{"name": n, "uri": "https://radio.example.com/" + re.sub(r"[^a-z0-9]+", "-", n.lower()).strip("-") + ".mp3"}
                for n in RADIO_STATIONS]
    path.write_text(json.dumps(stations, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def print_next_steps(out, n):
    print(f"""
Done: {n} tracks in {out}

Copy to a device or emulator:
  adb push "{out}/Music/Sample Library" /sdcard/Music/
  adb push "{out}/import/playlists.json" /sdcard/Download/
  adb push "{out}/import/radio_stations.json" /sdcard/Download/

Then reboot (adb reboot) so that the media scanner indexes the files, and import the two
JSON files from the Playlists and Radio menus.""")


if __name__ == "__main__":
    main()
