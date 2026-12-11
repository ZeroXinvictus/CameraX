# CameraX

Native Android camera application built with Kotlin, Jetpack Compose, AndroidX CameraX 1.4, and Camera2 Interop with automatic hardware-to-software fallbacks so flagship features work across entry-level, mid-range, and flagship Android devices.

## Key Features

- **Optical & Fallback Zoom (0.5x / 1.0x / 2.0x + Pinch)**: Uses native logical ultrawide zoom when available, falls back to secondary physical back ultrawide camera IDs via Camera2 Interop, or activates a full-sensor 16:9 wide-FOV fallback on single-lens devices.
- **Universal Live Photo (iPhone-style Motion Photo)**: Continuous circular ring-buffer captures pre-shutter and post-shutter frames, encodes them to H.264 MP4 via `MediaCodec` + `MediaMuxer`, and embeds official Google Motion Photo XMP metadata (`GCamera:MotionPhoto`) into `MVIMG_*.jpg` with built-in press-and-hold playback.
- **HD Photo & Video Clarity**: `CAPTURE_MODE_MAXIMIZE_QUALITY`, JPEG 98 output, Camera2 high-quality edge/noise-reduction modes, adaptive unsharp mask sharpening, and dynamic 4K / 1080p / 720p video quality selection.
- **Night Mode & Day HDR**: Uses OEM CameraX `ExtensionMode.NIGHT` and `ExtensionMode.HDR` when supported, and automatically falls back to a 4-frame computational Night Stacking engine and a 3-EV exposure-bracketing Day HDR fusion engine on devices without OEM extensions.
- **Video Stabilization**: Enables hardware OIS + EIS / Preview Stabilization via CameraX and Camera2 Interop, with an automatic Gyroscope software stabilization fallback on phones without hardware EIS.
- **Focus Suite**: Tap-to-focus reticle, long-press AE/AF Lock, Continuous Auto-Focus (AF-C), Manual Focus slider (`LENS_FOCUS_DISTANCE`), Macro assist, and real-time Focus Peaking meter.
- **Real-Time Filters**: Natural, Vivid, Cinema, Teal, Warm Film, Matte, Classic, and Monochrome previewed live via `RenderEffect` and baked into saved photos with vignette and clarity tuning.
- **Pro Tools & Standard Controls**: Flash (Off/Auto/On/Torch), Timer (3s/5s/10s), Aspect Ratio (4:3/16:9/1:1), Composition Grids (3x3, Golden Ratio, Crosshair), Electronic Horizon Leveler, Live Luminance Histogram, Pro ISO/EV/WB controls, Hardware Volume Shutter, and Built-in Gallery with EXIF inspector.

## Automated Build (GitHub Actions)

Every push to `main` runs `.github/workflows/android-build.yml` on `ubuntu-latest` with JDK 17 and Gradle 8.11.1 to compile and upload both `CameraX-Debug-APK` and `CameraX-Release-APK` artifacts.
