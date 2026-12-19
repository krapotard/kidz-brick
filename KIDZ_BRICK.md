# Kidz Brick

**Kidz Brick** is a fork of [Kidz-Y1](https://github.com/pcorbel/kidz-y1) by [pcorbel](https://github.com/pcorbel),
a kid-friendly player for the **Innioasis Y1** (480×360 screen, click wheel, Android 4.2.2, MediaTek MT6572).
The original project and its idea are entirely pcorbel's work; this fork builds on it, under the same
[Apache License 2.0](LICENSE). It is a personal project, shared in case it is useful to other parents.

> Not affiliated with, endorsed by, or supported by Innioasis or pcorbel.
> Flashing a device can brick it. Use at your own risk.

## What Kidz Brick changes

All changes are listed in the git history of this fork. The main ones:

- **LEGO-brick look**: studded base plate, brick-shaped carousel on the home screen, brick progress bar.
- **Home carousel**: Music, Stories, Radio, Settings, Power off.
- **FM radio** screen and simplified **settings** (brightness, volume cap, screen timeout, auto power-off).
- **Audiobooks**: `.m4b` / `.m4a` with chapters, and resume where you left off.
- **Tracks screen**: each track shows its own cover if an image with the same name sits next to the audio file
  (`Chapter 1.m4b` → `Chapter 1.jpg`); otherwise a **number built from coloured bricks** (1, 2, 3…).
- **Albums with a single track** start playing directly, no extra click.
- **Albums screen**: title, real `n / N` counter, two-line caption (artist / album from the folder name `Artist - Album`).
- **USB behaviour**: plugging in shows the stock Android storage screen; unplugging returns to Kidz.
- A short "plop" navigation sound (the dry system key tick is muted).
- **Languages**: English, French and Spanish, with a "Language" line at the bottom of the settings screen.
  Until one is chosen, the system language is used (English if it is not one of the three).
  To add a language: add its code and name in `utils/Lang.java` and a `res/values-xx/strings.xml`.
- The carousel always opens on **Music** after power-on.
- Optional self-update: put an `update.apk` in the `Kidz` folder of the card.

## Design choices, and what is left out on purpose

Kidz Brick is built for one 8-year-old and a click wheel, not for the general public. Several things are
**deliberately** missing or restricted.

**Bluetooth is not exposed in the Kidz interface.** It was not carried over on purpose: there is no pairing
screen, no device list, nothing to get lost in.

**Ergonomics first.** The whole interface is thought around a child and the wheel:
- one choice per screen, big carousels with large labels, covers instead of text lists;
- no playlists, no tags to edit: the folders on the card *are* the library;
- a track is recognised by its own cover or, failing that, by a big coloured brick number, never by a row of
  identical thumbnails;
- no pointless clicks: an album with one track plays straight away, and Back skips the empty list too;
- audiobooks resume where they stopped; the settings screen has a volume cap;
- a short, soft "plop" confirms each move, and Android's dry key tick is muted, even right after power-on;
- plugging the Y1 into a computer shows the stock Android interface, **including Android's own settings**, so a
  parent can still reach them there; unplugging brings the child back into Kidz. On a plain mains charger,
  Kidz stays on screen.

**The radio is a whitelist, not a tuner.** A child should not be able to dial through the whole FM band.
Kidz Brick drives the MediaTek FM chip directly (the stock `FMRadioNative` class from the Y1's own FMRadio apk),
scans the band once, reads each station's RDS name, and **keeps only the stations you allow**:

- The list is the optional text file `Kidz/Radio.txt`, one entry per line:
  `RDSNAME=Display name` (an RDS name or part of it, case-insensitive), or `FREQUENCY=Display name`
  (for example `97.8=France Culture`) for stations that send no usable RDS name; those are tuned directly
  and kept if the signal is strong enough. Lines starting with `#` are comments.
- Without that file, a small built-in default list is used. It reflects the author's region
  (southern France), so **replace it with your own stations**.
- The result is remembered, so later visits are instant; the scan is only redone on request.
- Safety net: if **none** of the whitelisted stations is found, Kidz shows every station it detected instead
  of an empty screen. If you want a strict whitelist, remove that fallback in `RadioActivity.java`.
- The radio screen writes a scan log to `Kidz/radio_log.txt`, handy to find the RDS names to put in `Radio.txt`.
- The FM antenna is the headphone cable: the radio needs wired headphones plugged in.

## Folder layout on the SD card

Profile folders keep their names whatever the interface language: Kidz looks for `Musique`, `Music` or `Música`
for the first tile, and `Histoires`, `Stories` or `Historias` for the second, and uses the first one that exists.

```
Kidz/
  Musique/
    <Artist - Album>/
      cover.jpg          (album cover; folder.jpg also works)
      01 - first.mp3
  Histoires/
    <Author - Title>/
      cover.jpg
      Tome 1.m4b
      Tome 1.jpg         (optional per-track cover)
```

## ROM

The Y1 needs the app installed as a *system* app (`sharedUserId android.uid.system`, signed with the
Android platform key). Kidz Brick therefore ships as a modified `system.img`
(app, boot animation, and a neutralised `app_switcher.sh` that otherwise kicks the app back to the stock UI).

- The signing key in `platform.jks` is the **public AOSP test platform key** (password `android`).
  It is not a secret.
- Flashing with SP Flash Tool, **Download Only**, only the `ANDROID` partition ticked. Never *Format All*.
  Your Kidz settings and playback positions are kept.
- The `system.img` is derived from Innioasis stock firmware, which is not ours to relicense:
  see the notes in the release page.

## Build

GitHub Actions builds the APK for every tag starting with `v` (workflow `.github/workflows/build-apk.yml`) and
attaches it, with its SHA256, to the release of that tag. It can also be started by hand from the Actions tab.

Requires JDK 17, Android SDK (API 34) and Gradle 8.13 (wrapper included). Then `gradlew assembleDebug`.
The APK is signed with `platform.jks` and only installs as a system app (or over an existing system install).

## Credits

- **pcorbel** — original [Kidz-Y1](https://github.com/pcorbel/kidz-y1) (Apache 2.0).
- [Innioasis Updater](https://innioasis.app/) community — Y1 tooling and firmware knowledge.
- Kidz Brick changes by the contributors of this fork.
