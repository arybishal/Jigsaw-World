# ASSET_MANIFEST.md - Bundled Asset Register

Every bundled asset needs a record here: source, license, attribution and local filename.
Do not ship an asset without a row.

## 1. Owner-provided art and audio pack (received 27 December 2026)

Source: `JigsawJourney-Assets.zip`, supplied by the project owner. The owner's own manifest says every asset was generated for this project, with no stock or placeholder material. License: original work, project-owned. No attribution is required. Do not reuse these files in another product.

### 1.1 Visual assets in the app

Location: `app/src/main/res/drawable-nodpi/`. Format: WebP.

| Local file | Source file | Size | Use | In app now |
|---|---|---|---|---|
| `ic_3d_home.webp` | `icons/home.webp` | 168x168 | Home tab icon | Yes |
| `ic_3d_levels.webp` | `icons/levels.webp` | 168x168 | Collections tab icon | Yes |
| `ic_3d_photo.webp` | `icons/photo.webp` | 168x168 | My Photos tab icon | Yes |
| `ic_3d_star.webp` | `icons/star.webp` | 168x168 | Gallery tab icon | Yes |
| `ic_3d_trophy.webp` | `icons/trophy.webp` | 168x168 | Achievements tab icon | Yes |
| `ic_3d_mascot.webp` | `icons/mascot.webp` | 168x168 | Home header mark | Yes |
| `ic_3d_hero.webp` | `icons/hero.webp` | 760x434 | Home hero artwork | Yes |
| `ic_3d_settings.webp` | `icons/settings.webp` | 168x168 | Settings action | Bundled, not used yet |
| `ic_3d_lock.webp` | `icons/lock.webp` | 168x168 | Locked level tile | Yes (Phase 3) |
| `ic_3d_play.webp` | `icons/play.webp` | 168x168 | Play / in-progress marker on level tile | Yes (Phase 3) |

### 1.2 Audio in the app

Location: `app/src/main/res/raw/`. Format: OGG (the compressed versions from the pack; the WAV originals are not bundled).

| Local file | Use |
|---|---|
| `bgm_home.ogg` | Home music loop, 26 s |
| `bgm_gameplay.ogg` | Gameplay music loop, 29.5 s |
| `sfx_button.ogg` | Button tap |
| `sfx_pickup.ogg` | Piece picked from tray |
| `sfx_snap.ogg` | Piece snaps into place |
| `sfx_join.ogg` | Two pieces join |
| `sfx_hint.ogg` | Hint reveal |
| `sfx_wrong.ogg` | Wrong drop |
| `sfx_shuffle.ogg` | Tray shuffle |
| `sfx_coin.ogg` | Reward |
| `sfx_unlock.ogg` | Level or collection unlock |
| `sfx_win.ogg` | Puzzle complete |
| `sfx_star.ogg` | Star awarded |

None of these sounds play yet. The audio hook is Phase 6 work.
The four generated MP3 effects from the earlier Phase 1 pass were removed and replaced by this set.

### 1.3 Pack assets not bundled yet

The pack also contains 10 chapter covers (`icons/chap0` to `chap9`), extra icons (`preview`, `hint`, `edge`, `shuffle`, `coin`, `music`, `sound`), and three large sprite sheets (2 icon sheets, 1 chapter cover sheet) plus a 1792x1024 key artwork. They stay out of the APK until their screens exist, to keep the build small. Add them with a row in this table when a screen uses them.

## 2. Launcher icon

| Asset | File | Status |
|---|---|---|
| Adaptive icon | `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` | Vector placeholder mark, original |
| Legacy icon | `app/src/main/res/mipmap/ic_launcher.xml` | Vector placeholder mark, original |

The 3D asset pack has no launcher icon. The final brand mark is still open (open question 9 in `DOCUMENTATION_REVIEW.md`). The hero art is a strong candidate for the store listing.

## 3. Content images - not yet sourced

The 100 classic level images, thumbnails and daily pool are **not** in the project yet. This pack covers interface art, not the 100 puzzle images. Phase 3 depends on the licensing decision (open question 1).

Required record fields per image: `levelId`, `title`, `collectionId`, source URL, author, license identifier, license URL, attribution text, download date, original dimensions, crop rectangle, asset filename, thumbnail filename, SHA-256 checksum.

Release gate: 100 of 100 rows complete, no duplicate checksums, no watermarks.

## 4. Fonts

The app uses the platform sans-serif family. No font file is bundled.
