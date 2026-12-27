# Purity Seal Printer

An Android app that writes purity seals for Warhammer 40,000 models and props and
prints them on a Bluetooth thermal printer. All text is generated on the phone;
the app has no internet permission and no accounts.

Kotlin, Jetpack Compose, Material 3. Android 6.0 (API 23) and later.

**[Download the APK](https://github.com/ErickDoppler/android-PuritySealPrinter/releases/latest)**,
open it on the phone and allow the installation.

| High Gothic | Gothic and English | Configuration |
|:---:|:---:|:---:|
| ![High Gothic seal under the Imperial Aquila](docs/screenshots/preview-high-gothic.png) | ![Space Marine oath with the Chapter badge](docs/screenshots/preview-mixed.png) | ![Category, format, language and emblem](docs/screenshots/seal.png) |

| Emblems | Batch |
|:---:|:---:|
| ![Emblem picker](docs/screenshots/emblems.png) | ![Print queue with three seals](docs/screenshots/batch.png) |

## Build

Needs a JDK 17–23 and an Android SDK with platform 35.

```
build.cmd                 REM Windows; build.sh does the same from a POSIX shell
build.cmd --test          REM unit tests first
build.cmd --install       REM and install on the attached phone
```

The APK lands in `out/purity-seal-printer-debug.apk`. It is signed with the debug
key: fine for sideloading, not for a store. The scripts use `JAVA_HOME`, or
`C:\workenv\jdk` and `C:\workenv\AndroidStudio` when those exist.

## Use

1. Switch the printer on and pair it in Android's Bluetooth settings.
2. On the **Printer** tab choose it. Its name picks a preset; check that it is right.
3. Press **Print test page**.
4. On the **Seal** tab choose category, language and length, then **Generate** and **Print**.

**STOP PRINTING** is on every tab while a job runs, and cancels a whole batch.

## Features

- **19 categories** plus random, each with its own vocabulary and tone, built from
  header, designation, invocation, declarations, wardings, vow and signature.
- **Languages:** High Gothic (Latin), English, or Gothic headings and vows around
  English text. Another language is one more `LanguagePack`.
- **Repeatable:** a seed always writes the same seal. Any one section can be rewritten,
  and a text can be locked. Hand edits are never overwritten without asking.
- **Length** in four sizes, or by characters or millimetres of paper. Sentences stay whole.
- **Caliban Angelus** seal font with emblems, three system fonts, sizes from 2 to 12 mm,
  bold, condensed, double height and width, narrow strips and cut guides.
- **Preview** drawn from the same bitmap that is sent to the printer.
- **Editor** with undo, redo and restore; library with favourites and history; batches of up to 20.
- **Printing** in small paced writes with progress, and a STOP that ends transmission.
- **Printer profiles** remembered per printer: width, speed, density, feed, start-up
  commands, code page, cutter (off by default).

### Editor markup

| Line starts with | Meaning |
|---|---|
| `# ` | heading |
| `= ` | centred line |
| `---` | divider |
| `@ skull` | emblem |
| `@@ skull` | small emblem |

### Emblems

The first ten are traced from the "extra" row of the font atlas, a Dark Angels set.
**Automatic** places them as below; any can also be chosen by hand.

| Emblem | Stands for | Placed on |
|---|---|---|
| `aquila` Imperial Aquila | the Imperium; worn by Captains | General, Inquisition, Anti-Xenos, Oath of Duty, Deathwatch, Sororitas; Captain's signature |
| `skull` Skull | a Chaplain | Anti-Chaos, Exorcism, Martyrdom; Chaplain's signature |
| `chapter` Winged sword | Dark Angels Chapter badge | Space Marine Oaths |
| `deathwing` Broken winged sword | Deathwing, First Company | a veteran's signature on a Space Marine oath |
| `battleline` Two-headed arrow | Battleline squads | a battle-brother's signature on a Space Marine oath |
| `crux` Crux Terminatus | honour badge of Terminator armour | Warding, Armour & Vehicle |
| `sword` Sword | arms; veterans | Weapon Consecration |
| `key` Key | things locked away | Warning / Forbidden |
| `watcher` Hooded figure | *probably* a Watcher in the Dark | Oath of Silence |
| `fire` Burst | *probably* the fire support marking | Anti-Tyranid, whose rites are of flame |
| `helix` Prime helix | an Apothecary | Medical; Apothecary's signature |
| `laurel` Laurel wreath | valour; the standard bearer | Battlefield Vow |
| `cog` Cogwheel | the Machine Cult | Mechanicus; tech-priest's signature |

The helix, laurel and cog are not in the atlas and were drawn for this app. The
Inquisition, Deathwatch and Sororitas have badges of their own that the atlas lacks,
so they carry the Aquila.

## Printer compatibility

Bluetooth **Classic** serial (SPP/RFCOMM) printers that accept ESC/POS. Low Energy
printers are listed but not supported.

| Printer | Status |
|---|---|
| YHK-CB7A (WalkPrint, 58 mm, 384 dots) | Tested from a Cat S62 Pro, Android 11: connect, status and battery query, full seal sent with the printer still on and answering afterwards, STOP part way, reconnect. **Printed output confirmed good on paper** (27 December 2026). |
| MTP-II, generic 58 mm and 80 mm | Presets only. **Never tested on hardware.** |

YHK printers get their own preset. An early version that sent a seal as many small
commands made the printer twitch and switch itself off. The preset now sets a low
density and sends each seal as one command. If it still happens, charge the printer
or lower **Density** under *Advanced*.

## Known limits

- **"Print complete" means every byte was sent.** Few of these printers report paper,
  so running out is not noticed.
- **STOP cannot recall what the printer already holds.** The app keeps about 4 mm of
  paper ahead (*Paper sent ahead*), and that much may still come out.
- **STOP can cut a graphics command in half**, leaving the printer waiting for the rest.
  The YHK preset therefore closes the link, which was measured to clear it; the next
  print reconnects by itself. Other presets stay connected and finish the cut command
  as a few millimetres of blank paper at the next job. *Disconnect on STOP* changes this.
- **Printer-font mode** has few sizes and no emblems, and the letter shapes are the
  printer's own. The app says so where it matters.
- The font has no accented or Cyrillic letters; Android's own font fills in.

## Tests

`testDebugUnitTest` covers the generator in every language, layout, ESC/POS bytes, pacing
and cancellation. These run against a recording stand-in for the printer, so they prove
what the app sends, not what a printer does with it.

## Font

`tools/build_font.py` traces `art/caliban-angelus-atlas.webp` into the TTF the app
ships. `:` `;` `'` `"`, dashes and the ellipsis were missing and are assembled from other glyphs.

## Layout

```
generator/   language packs, seal composer, markup, emblem placement
format/      layout, rendering to a 1-bit bitmap
escpos/      commands, printer profiles, job builder, status queries
print/       print engine, foreground service
bluetooth/   discovery, connection
data/        settings (DataStore), library (Room)
ui/          Compose screens and view model
```

## Contributing

Fork it and open a pull request. Only the owner approves pull requests and pushes to `main`.

## Licence

The code is under the [MIT licence](LICENSE). That licence does **not** cover:

- the Caliban Angelus font and its atlas (`art/`, `app/src/main/assets/fonts/`), whose author
  and terms are unknown to this project;
- the emblems, which depict designs of Games Workshop.

If you own either and want it removed, please open an issue.

This is an unofficial, non-commercial fan project, not endorsed by Games Workshop.
Warhammer 40,000 and its names and symbols belong to Games Workshop Limited.
