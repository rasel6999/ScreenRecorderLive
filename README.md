# Screen Recorder Live

A screen recorder with live streaming to YouTube, Facebook or any RTMP server.
Written in Kotlin Multiplatform: one Compose UI and one settings model, shared by Android, Android TV, Windows, macOS and Linux.

## Download

Sign in to GitHub first (this repository is private), then tap:

- **Android phone / TV:** [ScreenRecorderLive.apk](https://github.com/rasel6999/ScreenRecorderLive/releases/latest/download/ScreenRecorderLive.apk)
- **Windows:** [ScreenRecorderLive-1.0.0.msi](https://github.com/rasel6999/ScreenRecorderLive/releases/latest/download/ScreenRecorderLive-1.0.0.msi)
- **macOS:** [ScreenRecorderLive-1.0.0.dmg](https://github.com/rasel6999/ScreenRecorderLive/releases/latest/download/ScreenRecorderLive-1.0.0.dmg)
- **Linux:** [screenrecorderlive_1.0.0_amd64.deb](https://github.com/rasel6999/ScreenRecorderLive/releases/latest/download/screenrecorderlive_1.0.0_amd64.deb)

These links always point to the newest build.

## Features

**Android and Android TV**
- Record the screen to MP4 at 480p, 720p, 1080p or 1440p, 24/30/60 fps, auto or custom bitrate
- Premium dark design with a big record button, quick settings tiles and picker sheets
- Sound source like Samsung One UI: No sound, Media sounds, Media sounds and mic, Mic (Android 10+). Switch it or mute the mic while recording
- Pause and resume from the app, the floating bubble and the notification, also while live with a recording
- Floating bubble with timer, pause, mic, sound source, facecam and stop buttons
- Facecam (front camera) you can drag anywhere on screen. It shows in the video and the live stream
- Options sheet before every recording or live: sound source, file size, facecam and its background
- File size presets (Small, Medium, High) with an estimate per minute. Recordings use H.265 when the phone has it, H.264 otherwise
- Facecam backgrounds: default, remove background, blur, solid colour, gradient, or a picture from the gallery (ML Kit selfie segmentation). Circle, rounded or square shape, three sizes, mirror and border options
- Countdown before recording starts
- Watermark with text and/or a logo from the gallery, four corner positions, three sizes and opacity
- Stay ready after a recording: screen access is kept, so the next recording starts without the permission prompt (turn off in Settings)
- Video editor: keep or remove a part, change speed (0.5x to 2x), join more clips, saved as a new video (Media3 Transformer)
- Draw on the screen while recording, from the bubble's More menu
- Screenshot and 5 second GIF from the bubble, saved in Pictures/ScreenRecorderLive
- Shake to stop (off by default, turn on in Settings)
- Notification controls and a Quick Settings tile
- Portrait or landscape, with an option to match the screen shape
- Video list with thumbnails: play, share, delete
- **Live streaming** to YouTube, Facebook or a custom RTMP/RTMPS/SRT server with just the server URL and stream key, with automatic reconnect and adaptive bitrate
- Go live and save a recording at the same time
- Go live on YouTube and Facebook (and a custom RTMP server) at the same time from one encoder
- YouTube live chat in a floating window on screen, so viewers see it too (uses YouTube's chat page, no API key)

**Windows, macOS, Linux**
- Record the whole screen to MP4 with the bundled FFmpeg (libx264)
- Microphone, computer sound (Stereo Mix / VB-CABLE on Windows, BlackHole on Mac, PulseAudio on Linux) or both
- Live streaming to YouTube, Facebook or custom RTMP, and recording while live
- Same settings screen and video list as Android

## How to go live

**YouTube**
1. Open YouTube Studio, then Create > Go live > Stream.
2. Copy the **Stream key**. The server is already filled in (`rtmp://a.rtmp.youtube.com/live2`).
3. Paste the key in the app and tap **Go live on YouTube**.

**Facebook**
1. Open Facebook > Live video (or Live Producer on desktop) and pick **Streaming software**.
2. Copy the **Stream key**. The server `rtmps://live-api-s.facebook.com:443/rtmp` is already filled in.
3. Paste the key and tap **Go live on Facebook**.

**Custom**: paste the full RTMP/RTMPS/SRT URL and key of any server (Twitch, Kick, OBS server, your own nginx-rtmp).

## Project layout

```
shared/       Compose UI, settings, models (commonMain), used by every platform
androidApp/   Android + Android TV: MediaProjection, RootEncoder, overlays, service
desktopApp/   Windows / macOS / Linux: FFmpeg capture and streaming
```

## Build

GitHub Actions builds everything on every push to `main` and publishes the files on the **Releases** page as "Build N" (the newest one is marked Latest):
- `ScreenRecorderLive.apk`: install this on the phone or TV (signed with the debug key so it installs directly)
- `.msi`, `.dmg`, `.deb`: desktop installers for Windows, macOS and Linux

Push a tag like `v1.0.0` to make a named release.

Local build:

```bash
./gradlew :androidApp:assembleDebug                      # Android APK
./gradlew :desktopApp:run                                # run the desktop app
./gradlew :desktopApp:packageDistributionForCurrentOS    # installer for this OS
```

Requirements: JDK 17 or newer, Android SDK (compile SDK 37).

## Notes and limits

- Apps that block capture (Netflix, banking apps and similar) record as a black screen. Some apps also block internal audio.
- Some Android TV boxes do not allow screen capture.
- Going live on two platforms needs about twice the upload speed.
- Facebook live chat needs a Facebook developer app and token, so only the YouTube chat is shown for now.
- While screen access is kept, Android shows its screen sharing sign. Android 14 and newer still ask once per kept session.
- Desktop: no pause yet; Linux needs an X11 session (not Wayland); macOS needs Screen Recording permission.
- Before publishing on Google Play, replace the debug signing key with your own keystore.

## Licenses

- Facecam background effects use [ML Kit selfie segmentation](https://developers.google.com/ml-kit/vision/selfie-segmentation) (beta).
- Android streaming uses [RootEncoder](https://github.com/pedroSG94/RootEncoder) (Apache-2.0).
- The desktop app bundles FFmpeg from [JavaCV presets](https://github.com/bytedeco/javacpp-presets) in its **GPL** build (libx264). If you distribute the desktop installers, the GPL terms apply to them.
