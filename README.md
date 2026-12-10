# CameraX

Native Android camera application built on AndroidX CameraX, Jetpack Compose and Camera2 interop.

## Stack

| Layer | Choice |
|---|---|
| Language | Kotlin 2.0.21 |
| UI | Jetpack Compose (Material 3) |
| Camera | androidx.camera 1.4.0 (core, camera2, lifecycle, video, view) |
| Video grading | androidx.media3 transformer 1.5.1 |
| Min / target SDK | 24 / 35 |
| Build | Gradle 8.9, AGP 8.7.3 |

## Features

### Optics and zoom
- 0.5x, 1.0x and 2.0x switching driven by real lens discovery. `LensPlanner` reads `LENS_INFO_AVAILABLE_FOCAL_LENGTHS` and `SENSOR_INFO_PHYSICAL_SIZE` from every camera the device exposes and converts each lens to a 35mm equivalent, then classifies them into ultra-wide, main and telephoto roles.
- Ultra-wide and telephoto are bound as distinct physical cameras through a `CameraSelector` camera filter, so 0.5x and 2.0x are real optical switches on devices that have those lenses rather than digital crops.
- On devices with a single rear lens, 0.5x is emulated: `FilterEngine.applyFovExpansion` performs a radial fisheye resample that widens the field of view without cropping.
- Continuous pinch zoom over the full `ZoomState` range, with automatic label switching at 0.5, 1.0, 2.0 and a decimal fallback.

### Live Photo
- When Live Photo is enabled, a video segment is recorded around the shutter press and merged with the still frame.
- `MotionPhotoWriter` writes the official Motion Photo 1.0 layout: the JPEG is parsed segment by segment, any existing XMP block is removed, a fresh `Container:Directory` XMP block is injected with `Camera:MotionPhoto`, `MotionPhotoVersion`, `MotionPhotoPresentationTimestampUs` and per-item `Mime`, `Semantic` and `Length` attributes, then the MP4 payload is appended after the image data.
- The result is a single `.jpg` file that plays as an animated live photo in Google Photos and other compliant readers.

### Image quality
- Photo capture runs at `CAPTURE_MODE_MAXIMIZE_QUALITY` with JPEG quality 100 at a 4000x3000 target resolution and 4:3 aspect ratio.
- Video records at up to UHD using an ordered quality selector (`UHD`, `FHD`, `HD`) with `lowerQualityOrHigherThan(SD)` fallback so recording still succeeds on devices that lack 4K encoders.
- Preview stabilization is enabled where the platform supports it (API 30+), as is video stabilization on the `VideoCapture` use case.

### Night, day and focus
- NIGHT mode drives Camera2 interop with `CONTROL_AE_MODE_OFF`, a fixed `SENSOR_EXPOSURE_TIME` of 100ms and `SENSOR_SENSITIVITY` of 3200 for a long-exposure low-light frame.
- PRO mode exposes manual ISO, shutter time, white balance and focus distance, all applied as Camera2 capture request options.
- Focus modes AUTO, MACRO and MANUAL are mapped to `CONTROL_AF_MODE` values, and manual focus writes `LENS_FOCUS_DISTANCE`.
- Tap-to-focus uses a `MeteringPointFactory` from the `PreviewView`, with a visible focus reticle drawn by the Compose chrome.

### Filters
- Twelve filters: original, vivid, cinematic, noir, sepia, arctic, sunset, emerald, golden, mono_blue, film and fade.
- Each filter is a 4x5 colour matrix plus an optional second gradient pass using screen or multiply blend modes for shadow tinting and highlight lift.
- Photo filters are baked into the JPEG on the IO dispatcher before the file is written to MediaStore.
- Video filters run through media3 Transformer using an `RgbMatrix` implementation that reuses the exact same matrix values as the photo path, so a grade looks identical in stills and footage.

### Gallery

A capture strip opens from the thumbnail and control sheet, reading back the app's own MediaStore entries so photos and videos taken in the session are immediately browsable inside the app.

### Standard camera behaviour
- PHOTO, VIDEO, NIGHT and PRO modes.
- Flash cycle across off, auto, on and torch, with torch driven through `CameraControl.enableTorch`.
- Recording timer, grid overlay, live photo toggle, front and rear camera switch.
- MediaStore output under `Pictures/CameraX` and `Movies/CameraX` with pending-state handling so files are never visible half-written.

## Project layout

```
app/src/main/java/com/camerax/app/
  MainActivity.kt              permissions, PreviewView, Compose host
  camera/
    CameraEngine.kt            use case binding, capture, recording, state
    CameraModels.kt            shared state model
    LensPlanner.kt             lens discovery and classification
    MediaStoreSaver.kt         MediaStore writes
    MotionPhotoWriter.kt       Motion Photo 1.0 container writer
  imaging/
    FilterEngine.kt            colour matrices, gradient passes, FOV expansion
    VideoFilterProcessor.kt    media3 grading pipeline
    GalleryRepository.kt       MediaStore queries
  ui/
    CameraScreen.kt            screen composition
    components/                chrome, shutter, modes, zoom, filters, sheet
    theme/                     palette and typography
```

## Build

```bash
export ANDROID_HOME=/opt/android-sdk
./gradlew assembleDebug
```

## Tests

```bash
./gradlew testDebugUnitTest
```

`MotionPhotoWriterTest` verifies the Motion Photo container writer: the appended video payload lands at the expected offset, the Container XMP directory carries the correct item semantics, mime types, lengths and presentation timestamp, any pre-existing XMP block is removed, and a build without video data returns the original image unchanged.

## Release signing

The release variant is signed with a dedicated keystore when the signing environment variables are present, and falls back to the debug key otherwise:

```bash
export CAMERAX_KEYSTORE=/path/to/camerax-release.jks
export CAMERAX_KEYSTORE_PASSWORD=...
export CAMERAX_KEY_ALIAS=...
export CAMERAX_KEY_PASSWORD=...
./gradlew assembleRelease
```

The same variables are read by the CI workflow, so adding them as repository secrets produces a properly signed release artifact.

## CI

`.github/workflows/android.yml` runs on every push and pull request, installs JDK 17 and the Android SDK, builds both debug and release APKs, and uploads them as `CameraX-debug` and `CameraX-release` artifacts.
