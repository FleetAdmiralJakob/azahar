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

- **Background modes:** solid color, two-color gradient, image, and three built-in presets —
  *Violet Circuit*, *Graphite Gold* and *Glacier*.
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
  (three-panel poster) are also attached to the release.

## Demo

![Background comparison](docs/background-comparison.png)

![Iris, Pearl and Carbon handheld concepts](docs/handheld-skins.png)

The comparison shows the same test scene with a solid black background (left) and with the
*Tideway* background image (right). The handheld concepts are stylized renders for presenting the
three preset directions; the buttons shown there are part of the wallpaper artwork.

### Physical Android captures

These are direct captures from a physical Pixel 9 running a debug build of the fork, not emulator
or concept renders:

![Android mobile demo poster](docs/android-mobile.png)

The three-panel poster shows Violet Circuit live, Iris with a custom portrait layout, and Glacier
live on the Pixel 9. More captures:

- [Mobile demo clip](docs/android-mobile-demo.mp4) — 31 s, 720 × 1616, no audio.
- [Violet Circuit live](docs/android-violet-circuit.png) — live Tideway frame.
- [Glacier live](docs/android-glacier.png) — live Tideway frame.
- [Iris custom layout](docs/android-iris-layout.png) — Iris image with the custom portrait layout.
- [Glacier landscape](docs/android-landscape.png) — 2424 × 1080 landscape capture.

The complete still set, raw capture, test settings and caveats are in `Azahar-Review/Android/`
inside `Azahar-Evidence.zip`.

## Test status and limitations

- **Windows:** built and tested under Vulkan and OpenGL. The Qt configuration dialog, background
  switching, screen positions and an internal screenshot capture were verified. The background
  placement tests in `src/tests/core/background.cpp` pass.
- **Android:** the debug APK was installed and played on a physical Pixel 9 (`tokay`) running
  Android 17 / API 37 (`arm64-v8a`, 1080 × 2424). Using an isolated test data path, the following
  were verified: the Settings → Layout → Background screen; solid, gradient and image modes;
  Violet Circuit and Glacier rendering with matching themed touch controls; Tideway running and
  animating; switching from Violet Circuit to Glacier while emulation is running; Iris selection
  through Android's DocumentsUI picker with persistence; a custom portrait layout with Iris; a
  landscape capture at 2424 × 1080; and settings surviving a fresh launch. The JVM unit tests pass.
- **Android caveats:** the APK is a debug build, not a production release-signed package. The Iris
  artwork is 1080 × 2340 while the Pixel 9 display is 1080 × 2424, so Fill (crop) trims a small
  amount at the edges. The supplied Iris/Pearl/Carbon PNGs are static artwork: painted buttons in
  the image do not respond to touch, and Pearl/Carbon were not separately verified on Android.
  Only Violet Circuit and Glacier automatically theme the existing touch overlay. Returning from
  the home screen in the isolated test sometimes reloaded emulation and once stayed on
  "Loading…"; force-stopping and launching again recovered with settings preserved. Results cover
  one device, one Android version and one test scene.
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
- **Android:** run `./gradlew assembleVanillaDebug` in `src/android`. Unit tests run with
  `./gradlew testDebugUnitTest`.
- **Core placement tests:** the `tests` target includes `core/background.cpp` (Catch2).

## Relationship to upstream

Related upstream discussions:

- [azahar-emu/azahar#247](https://github.com/azahar-emu/azahar/issues/247) — Custom Backgrounds/Skins
- [azahar-emu/azahar#1246](https://github.com/azahar-emu/azahar/issues/1246) — custom themes/backgrounds
- [azahar-emu/azahar#1715](https://github.com/azahar-emu/azahar/issues/1715) — custom overlays
- [AzaharPlus/AzaharPlus#111](https://github.com/AzaharPlus/AzaharPlus/issues/111) — picture backgrounds (closed, redirected to upstream)

No pull request has been opened against Azahar. This repository exists so the implementation and
the demos can be referenced in those discussions.
