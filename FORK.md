# Custom Backgrounds fork

This is [FleetAdmiralJakob](https://github.com/FleetAdmiralJakob)'s experimental fork of
[Azahar](https://github.com/azahar-emu/azahar). It adds user-selectable backgrounds behind the
emulated screens and a matching handheld skin system on Android. It is a personal proof-of-concept
and reference implementation, **not an upstream contribution**.

It is based on Azahar **2127.1** (commit `b354888`) and lives on the `custom-backgrounds` branch.

> **AI disclosure:** Most of the code, artwork and tooling in this fork was written with heavy AI
> assistance and reviewed iteratively by the fork owner. Azahar's [AI policy](AI-POLICY.md) prohibits
> upstream contributions that consist of a substantial portion of AI-written code, so this fork is
> published as a standalone reference and is not submitted as a pull request.

## Features

- **Background modes:** solid color, two-color gradient, image, and three shared presets —
  *Violet Circuit*, *Graphite Gold* and *Glacier*. Android also includes *Iris*.
- **Image sizing:** Fill (crop), Fit (whole image), Stretch, Original size and Tile.
- **Adjustments:** zoom (5–500 %), horizontal/vertical offset, opacity, 90° rotations, horizontal
  mirroring and reset.
- **Live preview on Windows:** screen-position masks, unmasked preview and drag-to-position.
- **Presets menu on Windows:** PNG files placed in the `Backgrounds/` folder next to `azahar.exe`
  appear in the Customize dialog.
- **Renderer support:** backgrounds are composited in both the Vulkan and OpenGL backends and are
  shared between the desktop and Android native renderer. They follow screen swap, orientation and
  custom layouts, and are included in Azahar's own screenshots.
- **Android skins:** each preset also themes Azahar's existing touch buttons and generates matching
  case artwork. Touch input geometry is unchanged.
- **Per-game backgrounds on Android:** background settings participate in Azahar's per-game
  overrides. On Windows the background is saved globally.
- **Separate Android debug app:** `org.azahar_emu.azahar.debug` installs alongside regular Azahar.

## Where to find it

- **Windows:** Emulation → Configure → Graphics → Layout → Background → Customize…
- **Android:** Settings → Layout → Background

## Downloads

See the [Releases](https://github.com/FleetAdmiralJakob/azahar/releases/latest) page for:

- `Azahar-Backgrounds-Windows.zip` — 64-bit Windows build (MXE) based on Azahar 2127.1.
- `Azahar-Backgrounds-Android-arm64.apk` — debug build for arm64 Android devices.
- Demo and evidence packs: `Azahar-Hintergruende.zip` (three preset backgrounds with setup notes),
  `Azahar-Evidence.zip` (side-by-side comparison, Windows and Android captures, test notes and
  pixel-check scripts) and `Azahar-Medien.zip` (desktop posters and trailer plus the mobile poster,
  mobile clip and Android stills).
- Mobile demo preview: `Azahar-Mobile-Demo.mp4` (31 s, 720 × 1616) and `Azahar-Mobile.png`
  (current Iris screenshot) are also attached to the release.

## Demo

![Background comparison](docs/background-comparison.png)

![Iris, Pearl and Carbon handheld concepts](docs/handheld-skins.png)

The comparison shows the same test scene with a solid black background (left) and with the
*Tideway* background image (right). The handheld concepts are stylized renders for presenting the
three preset directions; the buttons shown there are part of the wallpaper artwork.

### Physical Android captures

Glacier now draws the camera area and the game background at the same scale. The facets
continue across the top edge of the game surface. Tile mode retains the earlier treatment.
See `Android/Glacier/` in the evidence ZIP for the before and after captures.

<img src="docs/android-glacier.png" alt="Glacier in portrait on Pixel 9" width="340">

Choose **Settings → Layout → Background → Iris** on Android. The [native Iris skin](https://github.com/FleetAdmiralJakob/azahar/tree/967d2e05d8391c535680acf68bd0b7521173c4bb)
draws the buttons on the actual touch controls. The original, unchanged Iris PNG from the download
also activates this skin when the file provider reports its size. For edited images, select the preset
directly. Iris fits the screen automatically and leaves the camera clear.

<img src="docs/android-iris-layout.png" alt="Iris with a single set of touch controls on Pixel 9" width="340">

See `Android/Iris/` in [Azahar-Evidence.zip](https://github.com/FleetAdmiralJakob/azahar/releases/download/v2127.1-backgrounds/Azahar-Evidence.zip)
for the import check, standard layout and A-button press. The following captures predate native Iris.

- [Mobile demo clip](docs/android-mobile-demo.mp4) — 31 s, 720 × 1616, no audio.
- [Violet Circuit live](docs/android-violet-circuit.png) — live Tideway frame.
- [Glacier landscape](docs/android-landscape.png) — 2424 × 1080 landscape capture.

The complete still set, raw capture, test settings and caveats are in `Android/`
inside `Azahar-Evidence.zip`.

## Test status and limitations

- **Windows:** built and tested under Vulkan and OpenGL. The Qt configuration dialog, background
  switching, screen positions and an internal screenshot capture were verified. The background
  placement tests in `src/tests/core/background.cpp` pass.
- **Earlier Android update (5685d26)** — Installed the debug APK on a physical Pixel 9 running Android 17
  (API 37, arm64). All three presets and the Iris, Pearl and Carbon PNGs rendered in Tideway at
  1080 × 2424. With gameplay inset, Iris and Glacier filled the previously black 173-pixel strip.
  In that earlier build the camera area used a scaled copy, which could repeat parts of the artwork.
  Other devices and landscape cutouts remain unverified on this build.
- **Earlier Android tests** covered live switching, the image picker, custom placement, Glacier in
  landscape and settings after restart. The current Android JVM task reported `NO-SOURCE`.
- **Controls** — Iris, Graphite Gold, Violet Circuit and Glacier restyle the existing controls. Pearl and Carbon
  are static artwork. Painted buttons can be offset from the touch targets. Fill can crop the edges.
- **Resume** — Save in-game before leaving the app. In earlier testing, returning from Home
  sometimes restarted emulation and once left it on “Loading…”. Save reliability remains untested.
- Background settings are global on Windows and per-game capable on Android.
- The handheld skins only restyle existing buttons; they do not move or add touch controls.
- Still images are supported up to 64 megapixels and are scaled to fit a 4096 × 4096 texture.
  Animated images use a single frame. If the selected file cannot be read, Azahar falls back to the
  base color.
- No emulator save or input behavior was changed by this fork. Save reliability was **not** tested
  in this pass, and the fork makes **no claim** to fix the earlier save-loss report on regular
  Azahar.

## Building

The fork uses the normal Azahar build system:

- **Windows desktop:** configure with CMake and build the `citra_meta` target (the executable is
  `azahar.exe`). Preset PNGs belong in a `Backgrounds/` directory next to the executable.
- **Android:** run `./gradlew assembleVanillaDebug` in `src/android`.
- **Core placement tests:** the `tests` target includes `core/background.cpp` (Catch2).

## Relationship to upstream

Related upstream discussions:

- [azahar-emu/azahar#247](https://github.com/azahar-emu/azahar/issues/247) — Custom Backgrounds/Skins
- [azahar-emu/azahar#1246](https://github.com/azahar-emu/azahar/issues/1246) — custom themes/backgrounds
- [azahar-emu/azahar#1715](https://github.com/azahar-emu/azahar/issues/1715) — custom overlays
- [AzaharPlus/AzaharPlus#111](https://github.com/AzaharPlus/AzaharPlus/issues/111) — picture backgrounds (closed, redirected to upstream)

No pull request has been opened against Azahar. This repository exists so the implementation and
the demos can be referenced in those discussions.
