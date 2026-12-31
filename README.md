# Capacitor Camera Preview Plugin

Show a live camera preview inside your Capacitor app, behind or around your own UI, and capture photos, frames and video. Build custom camera screens, scanners and AR-style overlays.

<a href="https://capgo.app/?ref=plugin_camera_preview"><img src="https://capgo.app/readme-banner.svg?repo=Cap-go/capacitor-camera-preview" alt="Capgo - Build Capacitor apps with AI, ship updates instantly" /></a>

<div align="center">
  <p><b>Capgo</b>: push fixes to your Capacitor users in minutes, build signed iOS and Android apps without a Mac, and roll back in one click.</p>
  <h2><a href="https://capgo.app/register/?ref=plugin_camera_preview">➡️ Get started for free</a></h2>
  <p>14-day unlimited free trial. No credit card required</p>
</div>

> 🤖 **Building with an AI coding agent?** Install [Capgo skills](https://capgo.app/skills/?ref=plugin_camera_preview) so Claude Code, Codex, Cursor, Copilot, or Gemini CLI know how to install and use `@capgo/camera-preview` in your Capacitor app: `npx skills add Cap-go/capgo-skills`. Then ask your agent: *"Add @capgo/camera-preview to my Capacitor app and wire it up."* [Agent setup guides](https://capgo.app/agents/?ref=plugin_camera_preview) · [Hosted MCP](https://capgo.app/docs/ai/mcp/?ref=plugin_camera_preview)

<p align="center">
  <img src="https://raw.githubusercontent.com/Cap-go/capacitor-camera-preview/main/assets/github-social-preview.png" alt="@capgo/camera-preview for Capacitor apps" width="300" />
</p>

## Built and maintained with AI

We build, improve and fix our plugins with heavy use of AI, so issues usually get fixed in under a day and pull requests get feedback the same day. A human still reviews, tests and merges 50+ pull requests daily.

- Most plugin issues get a fix pull request the same day, often within a couple of hours, and are usually resolved in one to two days.
- Every pull request goes through our AI review system, usually within minutes.
- Our AI pre-checks tests, code review, conventions and security, then a human reviews, tests and merges.
- A human, Martin, reviews, tests and merges 50+ pull requests every day.
- In the last 90 days, 95% of plugin issues were resolved.

[Learn more about how we build with AI](https://capgo.app/docs/plugins/ai-engineering/)

## Key features

- **Foldable ready**: re-lays out on fold and unfold. See [Foldables, tablets and split screen](#foldables-tablets-and-split-screen).
- **Live preview**: `start()` and `stop()` with position, size, opacity and aspect ratio control.
- **Capture**: `capture()` for full photos and `captureSample()` for quick frames from the stream.
- **Per-call rotation**: force the orientation of a photo or video with `rotation`, even when your app UI is locked. See [Per-call capture rotation](#per-call-capture-rotation).
- **Video**: `startRecordVideo()` and `stopRecordVideo()` with quality, codec, frame rate and stabilization settings.
- **Camera controls**: flash, zoom, focus, exposure, white balance, `flip()` and `setDeviceId()` to pick a lens.
- **Barcode scanning**: `startBarcodeScanner()` with `barcodeScanned` events while the preview keeps running.
- **Platforms**: iOS, Android and Web. iOS uses AVFoundation, Android uses CameraX. Web supports a subset (preview, capture and basic controls).

![NPM Version](https://img.shields.io/npm/v/%40capgo%2Fcamera-preview)
![NPM Downloads](https://img.shields.io/npm/dy/%40capgo%2Fcamera-preview)
![GitHub Repo stars](https://img.shields.io/github/stars/Cap-go/capacitor-camera-preview)
![GitHub Actions Workflow Status](https://img.shields.io/github/actions/workflow/status/Cap-go/capacitor-camera-preview/.github%2Fworkflows%2Fbuild.yml)
![GitHub License](https://img.shields.io/github/license/Cap-go/capacitor-camera-preview)
![Maintenance](https://img.shields.io/maintenance/yes/2025)

<p>
  Capacitor plugin that allows camera interaction from Javascript and HTML<br>(based on cordova-plugin-camera-preview).
</p>

## Why Camera Preview?

A **free**, **fully-featured** alternative to paid camera plugins, built for maximum flexibility and performance:

- **Complete UI control** - Build your own camera interface with HTML/JS overlays instead of native constraints
- **Full hardware access** - Manual focus, zoom, exposure controls, flash modes, multiple cameras
- **Video recording** - Record with custom settings, no arbitrary limitations
- **Universal device support** - Tested across hundreds of Android and iOS devices
- **Performance optimized** - Direct camera stream access, efficient memory usage
- **Modern package management** - Supports both Swift Package Manager (SPM) and CocoaPods (SPM-ready for Capacitor 9)
- **Same JavaScript API** - Compatible interface with paid alternatives

Unlike restrictive paid plugins, you get full camera control to build exactly the experience you want - from QR scanners to professional video apps.

<br>

This plugin v9 targets Capacitor 9 (iOS 16+ and Android minSdk 26+).

Use v8 for Capacitor 8, v7 for Capacitor 7, and v6 for Capacitor 6 and below.

**PR's are greatly appreciated.**

-- [@riderx](https://github.com/riderx), current maintainers

Remember to add the style below on your app's HTML or body element:

```css
:root {
  --ion-background-color: transparent !important;
}
```

Take into account that this will make transparent all ion-content on application, if you want to show camera preview only in one page, just add a custom class to your ion-content and make it transparent:

```css
.my-custom-camera-preview-content {
  --background: transparent;
}
```

If the camera preview is not displaying after applying the above styles, apply transparent background color to the root div element of the parent component
Ex: VueJS >> App.vue component
```html
<template>
  <ion-app id="app">
    <ion-router-outlet />
  </ion-app>
</template>

<style>
#app {
  background-color: transparent !important;
}
<style>
```

If it don't work in dark mode here is issue who explain how to fix it: https://github.com/capacitor-community/camera-preview/issues/199

<!-- # Features

<ul>
  <li>Start a camera preview from HTML code.</li>
  <li>Maintain HTML interactivity.</li>
  <li>Drag the preview box.</li>
  <li>Set camera color effect.</li>
  <li>Send the preview box to back of the HTML content.</li>
  <li>Set a custom position for the camera preview box.</li>
  <li>Set a custom size for the preview box.</li>
  <li>Set a custom alpha for the preview box.</li>
  <li>Set the focus mode, zoom, color effects, exposure mode, white balance mode and exposure compensation</li>
  <li>Tap to focus</li>
</ul> -->

## Foldables, tablets and split screen

The camera preview re-lays out when the window width changes (fold, unfold, Split View or multi-window) while keeping your size, position and aspect-ratio settings. Some changes are left to you:

- A height-only decrease, such as the keyboard opening, does not re-lay out the preview on either platform (a change that also alters the width still does). A height increase past the last laid-out height, such as the keyboard closing, re-lays out auto-sized previews; on Android a preview with explicit geometry (below) stays as it is.
- On iOS with `rotateWhenOrientationChanged: false`, a fold that also changes orientation does not re-lay out the preview.
- On Android, a preview with explicit geometry keeps its size and position when the width changes: one placed with `setPreviewSize`, one started with `x`, `y`, `width` or `height`, or one after `setAspectRatio` was called with `x` or `y` (Android ignores those coordinates and centres the preview, but then stops following resizes). Only auto-sized previews that are centred or anchored to the top or bottom move.

In those cases, call `setPreviewSize` with the new `x`, `y`, `width` and `height` yourself. The preview still keeps a camera aspect ratio, so the result may not be your exact rectangle: on iOS the rectangle is fitted to the active ratio (a 300×200 request in portrait 16:9 becomes 112.5×200), and on Android the requested size can select a different capture ratio and rebind the camera (300×200 switches a 16:9 session to 4:3). After `setPreviewSize` the size is explicit on both platforms, so later resizes other than an orientation change (for example the keyboard closing) keep it; an orientation change can reset it. Call `setPreviewSize` again after such a resize, or stop the camera and start it without `x`, `y`, `width` and `height` to return to automatic sizing. Known Android limitation (unchanged by this release): `setPreviewSize` does not map `y` to an exact WebView-relative position. Android decides from where the WebView starts on screen. When it starts below screen y=0 (for example under a status bar that is not edge-to-edge), a positive `y` gets that screen offset twice (and no safe-area inset), and `x: 0, y: 0` places the preview at the top-left of its container with no offset, which matches the WebView's top only when the container starts where the WebView does. When the WebView starts at screen y=0 and `includeSafeAreaInsets` is on, a positive `y` gets the top safe-area inset instead. A negative `y` is clamped to 0, and so is the `y` in the bounds `setPreviewSize` returns, so those bounds do not always show where the preview sits relative to the WebView. `setAspectRatio` is not a substitute: it ignores `x` and `y` and recentres the preview on both platforms, and on Android it does nothing when the ratio is unchanged and no coordinates are passed.

- **iPhone Duo**: the example app was tested on the iPhone Duo simulator (iOS 27.2) through a live fold and unfold. The simulator has no camera, so the native preview relayout is covered by unit tests and still needs a check on a physical foldable.
- **Android foldables (Galaxy Z Fold, Pixel Fold), tablets and multi-window**: auto-sized and anchored previews follow the live window width instead of a size cached at launch, and size, position and video settings survive the relayout.

## Good to know

Video and photo taken with the plugin are never removed, so do not forget to remove them after used to not bloat the user phone.

use https://capacitorjs.com/docs/apis/filesystem#deletefile for that


## Touch & Gestures (JS‑Driven)

- Native tap‑to‑focus and pinch‑to‑zoom gesture handling are intentionally disabled on both Android and iOS.
- Handle all user interactions in your HTML/JS layer, then call the plugin methods:
  - Focus: `await CameraPreview.setFocus({ x, y })` with normalized coordinates (0 to 1) relative to the preview bounds.
  - Zoom: `await CameraPreview.setZoom({ level })` using your own gesture/UI logic.
- Rationale: native gesture recognizers can conflict with your HTML touch handlers and block UI interactions. Keeping gestures in JS guarantees your UI receives touches as intended.
- The `enableZoom` start option is removed. Use JS gestures + `setZoom(...)`.
- Tip: When using `toBack: true`, the WebView is in front of the camera and receives touches; design your overlay UI there and drive focus/zoom through the JS API.

## Fast base64 from file path (no bridge)

When using `storeToFile: true`, you can avoid sending large base64 strings over the Capacitor bridge:

```ts
import { CameraPreview, getBase64FromFilePath } from '@capgo/camera-preview'

await CameraPreview.start({ storeToFile: true });
// Take a picture and get a file path
const { value: filePath } = await CameraPreview.capture({ quality: 85 })

// Convert the file to base64 entirely on the JS side (fast, no bridge)
const base64 = await getBase64FromFilePath(filePath)

// Optionally cleanup the temp file natively
await CameraPreview.deleteFile({ path: filePath })
```


## Exposure controls (iOS & Android)

This plugin exposes camera exposure controls on iOS and Android:

- Exposure modes: `"AUTO" | "LOCK" | "CONTINUOUS" | "CUSTOM"`
- Exposure compensation (EV bias): get range `{ min, max, step }`, read current value, and set new value

Platform notes:

- iOS: The camera starts in `CONTINUOUS` by default. Switching to `AUTO` or `CONTINUOUS` resets EV to 0. The `step` value is approximated to 0.1 since iOS does not expose the bias step.
- Android: AE lock/unlock and mode are handled via CameraX + Camera2 interop. The `step` value comes from CameraX `ExposureState` and may vary per device.

Example (TypeScript):

```ts
import { CameraPreview } from '@capgo/camera-preview';

// Query supported modes
const { modes } = await CameraPreview.getExposureModes();
console.log('Supported exposure modes:', modes);

// Get current mode
const { mode } = await CameraPreview.getExposureMode();
console.log('Current exposure mode:', mode);

// Set mode (AUTO | LOCK | CONTINUOUS | CUSTOM)
await CameraPreview.setExposureMode({ mode: 'CONTINUOUS' });

// Get EV range (with step)
const { min, max, step } = await CameraPreview.getExposureCompensationRange();
console.log('EV range:', { min, max, step });

// Read current EV
const { value: currentEV } = await CameraPreview.getExposureCompensation();
console.log('Current EV:', currentEV);

// Increment EV by one step and clamp to range
const nextEV = Math.max(min, Math.min(max, currentEV + step));
await CameraPreview.setExposureCompensation({ value: nextEV });
```

Example app (Ionic):

- Exposure mode toggle (sun icon) cycles through modes.
- EV controls (+/−) are placed in a top‑right floating action bar, outside the preview area.


## Barcode scanning

Barcode scanning reuses the active camera preview, so the preview can still sit behind the WebView while your HTML overlay stays interactive.

```ts
import { CameraPreview } from '@capgo/camera-preview';

await CameraPreview.addListener('barcodeScanned', ({ barcodes }) => {
  console.log('Barcodes:', barcodes);
});

await CameraPreview.start({
  position: 'rear',
  toBack: true,
  barcodeScanner: {
    formats: ['qr_code'],
    detectionInterval: 500,
  },
});
```

Use `barcodeScanner: true` to scan all supported formats. You can also call `startBarcodeScanner()` and `stopBarcodeScanner()` after the preview is running to scan only during a specific flow.


## Per-call capture rotation

Your app is locked to portrait, but your user is holding the phone sideways. Or your own UI already knows exactly how the file should be oriented. The `rotation` option lets you decide, call by call, how a photo or a video is written to disk, instead of relying on the accelerometer guess.

- **Deterministic output on native**: on Android and iOS, pass `0`, `90`, `-90` or `180` and the file is written upright for that device pose.
- **Works on photos and video**: available on `capture()` and `startRecordVideo()` (video `rotation` is native only).
- **No extra setup**: omit it and the plugin keeps resolving the orientation from the device, exactly as before.
- **Per call, not global**: one capture can be forced to landscape while the next one follows the device.

**Web vs native:** on Android and iOS, `rotation` selects how the capture is oriented on disk (device poses: top edge left, right, and so on). On web, `rotation` does not read a device pose. It rotates the browser `MediaStream` frame clockwise in a canvas during `capture()`. For example, `rotation: 90` turns an upright 640x480 frame into a sideways 480x640 image. The same number can therefore produce different results than native capture when the browser feed layout does not match the phone sensor.

When to use it:

- Your app UI is rotation-locked but you still want landscape files, driven by your own sensor logic or a user toggle.
- Document, ID or check scanning flows where the output must always have the same orientation.
- Tests and automation where the device pose is not reliable, such as emulators and simulators.

On native, values are clockwise degrees tied to pose: `0` portrait upright, `90` landscape with the device top edge to the left, `-90` landscape with the top edge to the right, and `180` upside-down portrait. On web, the same numbers mean clockwise rotation of the captured frame only. `rotation` on `startRecordVideo()` is ignored on web.

```ts
import { CameraPreview } from '@capgo/camera-preview';

// enableVideoMode is required on Android for startRecordVideo(), photo capture keeps working.
await CameraPreview.start({ position: 'rear', toBack: true, enableVideoMode: true });

// Always write a landscape photo, even when the app UI is locked to portrait.
const photo = await CameraPreview.capture({ quality: 90, rotation: 90 });

// Record a video with the top edge of the device on the right.
await CameraPreview.startRecordVideo({ rotation: -90 });
const video = await CameraPreview.stopRecordVideo();
```

## Documentation

The most complete doc is available here: https://capgo.app/docs/plugins/camera-preview/

# Installation

You can use our AI-Assisted Setup to install the plugin. Add the Capgo skills to your AI tool using the following command:

```bash
npx skills add https://github.com/cap-go/capacitor-skills --skill capacitor-plugins
```

Then use the following prompt:

```text
Use the `capacitor-plugins` skill from `cap-go/capacitor-skills` to install the `@capgo/camera-preview` plugin in my project.
```

If you prefer Manual Setup, install the plugin by running the following commands and follow the platform-specific instructions below:

```
yarn add @capgo/camera-preview

or

npm install @capgo/camera-preview
```

Then run

```
npx cap sync
```

## Optional iOS CallKit support

CallKit phone-call observation is disabled by default (`iosCallKit: false`), including for direct
SPM and CocoaPods consumers. Apple App Review requires CallKit functionality to be deactivated
for apps available on the China mainland App Store. This plugin's phone-call observer uses CallKit
even though it does not provide calling features, so including it can trigger a review rejection
for camera-only apps and QR scanners. Keeping it disabled avoids adding that dependency to every
app by default; camera preview and barcode scanning do not require CallKit.

Only opt in if you need proactive phone-call detection and call-ended microphone recovery and
your app's distribution permits CallKit. Configure the consuming app:

```ts
import type { CapacitorConfig } from '@capacitor/cli';
import type { CameraPreviewConfig } from '@capgo/camera-preview';

const config: CapacitorConfig = {
  plugins: {
    CameraPreview: {
      iosCallKit: true,
    } satisfies CameraPreviewConfig,
  },
};

export default config;
```

Then run `bunx cap sync ios` and create a new native build. Like Social Login's provider selection,
the `capacitor:sync:before` hook reads `CAPACITOR_CONFIG` and configures both `Package.swift` and
the CocoaPods podspec. With `iosCallKit: false`, the CallKit import, observer, and delegate are
compiled out. Omitting the option also excludes CallKit. Setting it to `true` enables CallKit;
removing the option or setting it to `false` disables it again on the next sync.
Android and Web are unaffected.

AVFoundation capture-session interruption notifications and audio-priority error recovery remain
active in both modes. Without CallKit, the plugin cannot proactively detect an ongoing phone call
or use a call-ended callback to restore microphone input; recovery relies on capture-session events.
For camera-only scanning, continue to pass `disableAudio: true` to `start()`/`startBarcodeScanner()`.
That runtime option alone does **not** remove CallKit.

This setting applies to this plugin only; other native dependencies may still link CallKit.
It requires a native rebuild, not an OTA update. Direct SwiftPM consumers that do not run Capacitor
sync can opt in by removing `.define("CAPGO_CAMERA_PREVIEW_DISABLE_CALLKIT")` from this
package target's `swiftSettings`.

## Optional Configuration

To use certain features of this plugin, you will need to add the following permissions/keys to your native project configurations.

### Android

In your `android/app/src/main/AndroidManifest.xml`:

- **Audio Recording** (`disableAudio: false`):
  ```xml
  <uses-permission android:name="android.permission.RECORD_AUDIO" />
  ```

- **Saving to Gallery** (`saveToGallery: true`):
  ```xml
  <uses-permission android:name="android.permission.WRITE_EXTERNAL_STORAGE" />
  ```

- **Location in EXIF Data** (`withExifLocation: true`):
  ```xml
  <uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />
  <uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />
  ```

### iOS

In your `ios/App/App/Info.plist`, you must provide descriptions for the permissions your app requires. The keys are added automatically, but you need to provide the `string` values.

- **Audio Recording** (`disableAudio: false`):
  ```xml
  <key>NSMicrophoneUsageDescription</key>
  <string>To record audio with videos</string>
  ```

- **Saving to Gallery** (`saveToGallery: true`):
  ```xml
  <key>NSPhotoLibraryUsageDescription</key>
  <string>To save photos to your gallery</string>
  ```

- **Location in EXIF Data** (`withExifLocation: true`):
  ```xml
  <key>NSLocationWhenInUseUsageDescription</key>
  <string>To add location data to your photos</string>
  ```

- **Haptics during video recording** (`allowHapticsAndSystemSoundsDuringRecording: true`):
  When recording video with audio enabled (`disableAudio: false`), iOS suppresses haptic feedback by default. Opt in on `startRecordVideo()` to allow haptics while recording, for example to warn users before a time limit expires:

  ```typescript
  import { Haptics, ImpactStyle } from '@capacitor/haptics';

  await CameraPreview.startRecordVideo({
    disableAudio: false,
    allowHapticsAndSystemSoundsDuringRecording: true,
  });

  // Later, while recording:
  await Haptics.impact({ style: ImpactStyle.Medium });
  ```

## Extra Android installation steps

**Important** `camera-preview` 3+ requires Gradle 7.
Open `android/app/src/main/AndroidManifest.xml` and above the closing `</manifest>` tag add this line to request the CAMERA permission:

```xml
<uses-permission android:name="android.permission.CAMERA" />
<uses-permission android:name="android.permission.RECORD_AUDIO" />
<uses-permission android:name="android.permission.MODIFY_AUDIO_SETTINGS" />
<uses-permission android:name="android.permission.WRITE_EXTERNAL_STORAGE" />

```

For more help consult the [Capacitor docs](https://capacitorjs.com/docs/android/configuration#configuring-androidmanifestxml).

## Extra iOS installation steps

You will need to add two permissions to `Info.plist`. Follow the [Capacitor docs](https://capacitorjs.com/docs/ios/configuration#configuring-infoplist) and add permissions with the raw keys `NSCameraUsageDescription` and `NSMicrophoneUsageDescription`. `NSMicrophoneUsageDescription` is only required, if audio will be used. Otherwise set the `disableAudio` option to `true`, which also disables the microphone permission request.

## Extra Web installation steps

Add `import '@capgo/camera-preview'` to you entry script in ionic on `app.module.ts`, so capacitor can register the web platform from the plugin

### Example with Capacitor uploader:

Documentation for the [uploader](https://github.com/Cap-go/capacitor-uploader)

```typescript
  import { CameraPreview } from '@capgo/camera-preview'
  import { Uploader } from '@capgo/capacitor-uploader';


  async function record() {
    await CameraPreview.startRecordVideo({ storeToFile: true })
    await new Promise(resolve => setTimeout(resolve, 5000))
    const fileUrl = await CameraPreview.stopRecordVideo()
    console.log(fileUrl.videoFilePath)
    await uploadVideo(fileUrl.videoFilePath)
  }

  async function uploadVideo(filePath: string) {
    Uploader.addListener('events', (event) => {
      switch (event.name) {
        case 'uploading':
          console.log(`Upload progress: ${event.payload.percent}%`);
          break;
        case 'completed':
          console.log('Upload completed successfully');
          console.log('Server response status code:', event.payload.statusCode);
          break;
        case 'failed':
          console.error('Upload failed:', event.payload.error);
          break;
      }
    });
    try {
      const result = await Uploader.startUpload({
        filePath,
        serverUrl: 'S#_PRESIGNED_URL',
        method: 'PUT',
        headers: {
          'Content-Type': 'video/mp4',
        },
        mimeType: 'video/mp4',
      });
      console.log('Video uploaded successfully:', result.id);
    } catch (error) {
      console.error('Error uploading video:', error);
      throw error;
    }
  }
```

#<!-- capgo-related-plugins:start -->
## Related Capgo Plugins

### Looking for a smaller, single-purpose plugin?

If you only need one isolated capability from this plugin without the full feature set:

- [`@capgo/capacitor-barcode-scanner`](https://github.com/Cap-go/capacitor-barcode-scanner) ([docs](https://capgo.app/docs/plugins/barcode-scanner/)) — Focused alternative if you only need Native QR & barcode scanning (Apple Vision / AVFoundation on iOS, Google ML Kit on Android) and torch toggle. Turn-key native barcode/QR scanner plus reading barcodes from existing image files (`readBarcodesFromImage`) without building a custom camera UI or bundling full photo/video capture code.
- [`@capgo/capacitor-flash`](https://github.com/Cap-go/capacitor-flash) ([docs](https://capgo.app/docs/plugins/flash/)) — Focused alternative if you only need Device flashlight / torch on/off control. Minimal single-purpose flashlight/torch toggle with iOS torch intensity control and no camera preview session overhead.

### Complementary Capgo plugins

- [`@capgo/capacitor-document-scanner`](https://github.com/Cap-go/capacitor-document-scanner) ([docs](https://capgo.app/docs/plugins/document-scanner/)) — Camera-based document page capture with auto edge detection, cropping, and ML image cleanup (VisionKit / ML Kit). Pairs directly with `capacitor-ocr` for scan-to-text pipelines; use `capacitor-camera-preview` if you need a custom HTML camera UI instead of the native document scanner sheet.
- [`@capgo/capacitor-ocr`](https://github.com/Cap-go/capacitor-ocr) ([docs](https://capgo.app/docs/plugins/ocr/)) — Offline on-device OCR text recognition (Apple Vision / Google ML Kit) on captured or existing images. Pairs directly with `capacitor-document-scanner` or `capacitor-camera-preview` to extract text from scanned pages or captured photos.
- [`@capgo/capacitor-zebra-datawedge`](https://github.com/Cap-go/capacitor-zebra-datawedge) ([docs](https://capgo.app/docs/plugins/zebra-datawedge/)) — Hardware laser/imager barcode & RFID scanning via Zebra DataWedge on Zebra Android devices. Use instead of camera-based `capacitor-barcode-scanner` on rugged Zebra enterprise handhelds.
<!-- capgo-related-plugins:end -->


## GPU-to-Canvas Camera Mode (NativeSurface Mode A)

Install `@capgo/capacitor-native-surface` directly in your app so Capacitor discovers the native plugin. If you use `includePlugins`, include both packages. Apps using only the standard camera API can skip this step.

```sh
bun add @capgo/capacitor-native-surface@^9
bunx cap sync
```

**CocoaPods** ships the standard camera API by default. To use `CameraPreviewSurface`, add this line inside the app target in `ios/App/Podfile`, outside the generated `capacitor_pods` function.

```ruby
pod 'CapgoCameraPreview/NativeSurface', :path => '../../node_modules/@capgo/camera-preview'
```

Run `bunx cap sync ios` again. The generated `capacitor_pods` function should include `pod 'CapgoCapacitorNativeSurface', :path => '../../node_modules/@capgo/capacitor-native-surface'` from the direct install above. If you manage pods manually, add that local pod to the same target. Swift Package Manager needs no Podfile changes.

By default the canvas can restart after stopping. Opting into `useWorker: true` requires a new canvas and surface for each start.

Render the live native camera directly inside a DOM `<canvas>` using `@capgo/capacitor-native-surface` with zero transparent-WebView hacks, full CSS `border-radius`, scrolling, and HTML modals on top:

```ts
import { CameraPreviewSurface } from '@capgo/camera-preview';

const surface = new CameraPreviewSurface(canvasEl, { position: 'rear', fps: 60 });
await surface.start();
await surface.flip();
await surface.setZoom(2.0);
await surface.stop();
```

## API

<docgen-index>

* [`start(...)`](#start)
* [`stop(...)`](#stop)
* [`capture(...)`](#capture)
* [`captureSample(...)`](#capturesample)
* [`startBarcodeScanner(...)`](#startbarcodescanner)
* [`stopBarcodeScanner()`](#stopbarcodescanner)
* [`getSupportedFlashModes()`](#getsupportedflashmodes)
* [`setAspectRatio(...)`](#setaspectratio)
* [`getAspectRatio()`](#getaspectratio)
* [`setGridMode(...)`](#setgridmode)
* [`getGridMode()`](#getgridmode)
* [`checkPermissions(...)`](#checkpermissions)
* [`requestPermissions(...)`](#requestpermissions)
* [`getHorizontalFov()`](#gethorizontalfov)
* [`getSupportedPictureSizes()`](#getsupportedpicturesizes)
* [`setFlashMode(...)`](#setflashmode)
* [`flip()`](#flip)
* [`setOpacity(...)`](#setopacity)
* [`stopRecordVideo()`](#stoprecordvideo)
* [`startRecordVideo(...)`](#startrecordvideo)
* [`setVideoQuality(...)`](#setvideoquality)
* [`getVideoQuality()`](#getvideoquality)
* [`getSupportedVideoQualities()`](#getsupportedvideoqualities)
* [`setVideoCodec(...)`](#setvideocodec)
* [`getVideoCodec()`](#getvideocodec)
* [`getSupportedVideoCodecs()`](#getsupportedvideocodecs)
* [`isVideoStabilizationSupported()`](#isvideostabilizationsupported)
* [`getSupportedVideoStabilizationModes()`](#getsupportedvideostabilizationmodes)
* [`getVideoStabilizationMode()`](#getvideostabilizationmode)
* [`setVideoStabilizationMode(...)`](#setvideostabilizationmode)
* [`isRunning()`](#isrunning)
* [`getAvailableDevices()`](#getavailabledevices)
* [`getZoom()`](#getzoom)
* [`getZoomButtonValues()`](#getzoombuttonvalues)
* [`setZoom(...)`](#setzoom)
* [`getFlashMode()`](#getflashmode)
* [`removeAllListeners()`](#removealllisteners)
* [`setDeviceId(...)`](#setdeviceid)
* [`getDeviceId()`](#getdeviceid)
* [`getPreviewSize()`](#getpreviewsize)
* [`setPreviewSize(...)`](#setpreviewsize)
* [`setFocus(...)`](#setfocus)
* [`addListener('screenResize', ...)`](#addlistenerscreenresize-)
* [`addListener('orientationChange', ...)`](#addlistenerorientationchange-)
* [`addListener('barcodeScanned', ...)`](#addlistenerbarcodescanned-)
* [`addListener('barcodeScanError', ...)`](#addlistenerbarcodescanerror-)
* [`addListener('recordingFinished', ...)`](#addlistenerrecordingfinished-)
* [`addListener('cameraInterrupted', ...)`](#addlistenercamerainterrupted-)
* [`addListener('cameraInterruptionEnded', ...)`](#addlistenercamerainterruptionended-)
* [`deleteFile(...)`](#deletefile)
* [`getSafeAreaInsets()`](#getsafeareainsets)
* [`getOrientation()`](#getorientation)
* [`getExposureModes()`](#getexposuremodes)
* [`getExposureMode()`](#getexposuremode)
* [`setExposureMode(...)`](#setexposuremode)
* [`getExposureCompensationRange()`](#getexposurecompensationrange)
* [`getExposureCompensation()`](#getexposurecompensation)
* [`setExposureCompensation(...)`](#setexposurecompensation)
* [`getWhiteBalanceModes()`](#getwhitebalancemodes)
* [`getWhiteBalanceMode()`](#getwhitebalancemode)
* [`setWhiteBalanceMode(...)`](#setwhitebalancemode)
* [`getSupportedVideoFrameRates()`](#getsupportedvideoframerates)
* [`getVideoFrameRate()`](#getvideoframerate)
* [`setVideoFrameRate(...)`](#setvideoframerate)
* [`getPluginVersion()`](#getpluginversion)
* [Interfaces](#interfaces)
* [Type Aliases](#type-aliases)
* [Enums](#enums)

</docgen-index>

<docgen-api>
<!--Update the source file JSDoc comments and rerun docgen to update the docs below-->

The main interface for the CameraPreview plugin.

### start(...)

```typescript
start(options: CameraPreviewOptions) => Promise<{ width: number; height: number; x: number; y: number; }>
```

Starts the camera preview.

| Param         | Type                                                                  | Description                                 |
| ------------- | --------------------------------------------------------------------- | ------------------------------------------- |
| **`options`** | <code><a href="#camerapreviewoptions">CameraPreviewOptions</a></code> | - The configuration for the camera preview. |

**Returns:** <code>Promise&lt;{ width: number; height: number; x: number; y: number; }&gt;</code>

**Since:** 0.0.1

--------------------


### stop(...)

```typescript
stop(options?: { force?: boolean | undefined; } | undefined) => Promise<void>
```

Stops the camera preview.

| Param         | Type                              | Description                                       |
| ------------- | --------------------------------- | ------------------------------------------------- |
| **`options`** | <code>{ force?: boolean; }</code> | - Optional configuration for stopping the camera. |

**Since:** 0.0.1

--------------------


### capture(...)

```typescript
capture(options: CameraPreviewPictureOptions) => Promise<{ value: string; exif: ExifData; }>
```

Captures a picture from the camera.

If `storeToFile` was set to `true` when starting the preview, the returned
`value` will be an absolute file path on the device instead of a base64 string. Use getBase64FromFilePath to get the base64 string from the file path.

| Param         | Type                                                                                | Description                              |
| ------------- | ----------------------------------------------------------------------------------- | ---------------------------------------- |
| **`options`** | <code><a href="#camerapreviewpictureoptions">CameraPreviewPictureOptions</a></code> | - The options for capturing the picture. |

**Returns:** <code>Promise&lt;{ value: string; exif: <a href="#exifdata">ExifData</a>; }&gt;</code>

**Since:** 0.0.1

--------------------


### captureSample(...)

```typescript
captureSample(options: CameraSampleOptions) => Promise<{ value: string; }>
```

Captures a single frame from the camera preview stream.

| Param         | Type                                                                | Description                             |
| ------------- | ------------------------------------------------------------------- | --------------------------------------- |
| **`options`** | <code><a href="#camerasampleoptions">CameraSampleOptions</a></code> | - The options for capturing the sample. |

**Returns:** <code>Promise&lt;{ value: string; }&gt;</code>

**Since:** 0.0.1

--------------------


### startBarcodeScanner(...)

```typescript
startBarcodeScanner(options?: BarcodeScannerOptions | undefined) => Promise<void>
```

Starts barcode scanning on the active camera preview.

The scanner reuses the current camera session and emits `barcodeScanned` events.
Call `stopBarcodeScanner()` when scanning is no longer needed.

Android uses the lightweight Google Play Services ML Kit model. If the model is not installed yet,
first scans may return no result until Google Play Services finishes downloading it.

| Param         | Type                                                                    |
| ------------- | ----------------------------------------------------------------------- |
| **`options`** | <code><a href="#barcodescanneroptions">BarcodeScannerOptions</a></code> |

**Since:** 8.8.0

--------------------


### stopBarcodeScanner()

```typescript
stopBarcodeScanner() => Promise<void>
```

Stops barcode scanning while keeping the camera preview running.

**Since:** 8.8.0

--------------------


### getSupportedFlashModes()

```typescript
getSupportedFlashModes() => Promise<{ result: CameraPreviewFlashMode[]; }>
```

Gets the flash modes supported by the active camera.

**Returns:** <code>Promise&lt;{ result: CameraPreviewFlashMode[]; }&gt;</code>

**Since:** 0.0.1

--------------------


### setAspectRatio(...)

```typescript
setAspectRatio(options: { aspectRatio: CameraPreviewAspectRatio; x?: number; y?: number; }) => Promise<{ width: number; height: number; x: number; y: number; }>
```

Set the aspect ratio of the camera preview.

| Param         | Type                                                                                                                    | Description                                                                                                                                                                                                                                                                                                                    |
| ------------- | ----------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| **`options`** | <code>{ aspectRatio: <a href="#camerapreviewaspectratio">CameraPreviewAspectRatio</a>; x?: number; y?: number; }</code> | - The desired aspect ratio and optional position. - aspectRatio: The desired aspect ratio ('4:3', '16:9', or 'fill') - x: Optional x coordinate for positioning. If not provided, view will be auto-centered horizontally. - y: Optional y coordinate for positioning. If not provided, view will be auto-centered vertically. |

**Returns:** <code>Promise&lt;{ width: number; height: number; x: number; y: number; }&gt;</code>

**Since:** 7.5.0

--------------------


### getAspectRatio()

```typescript
getAspectRatio() => Promise<{ aspectRatio: CameraPreviewAspectRatio; }>
```

Gets the current aspect ratio of the camera preview.

**Returns:** <code>Promise&lt;{ aspectRatio: <a href="#camerapreviewaspectratio">CameraPreviewAspectRatio</a>; }&gt;</code>

**Since:** 7.5.0

--------------------


### setGridMode(...)

```typescript
setGridMode(options: { gridMode: GridMode; }) => Promise<void>
```

Sets the grid mode of the camera preview overlay.

| Param         | Type                                                         | Description                                        |
| ------------- | ------------------------------------------------------------ | -------------------------------------------------- |
| **`options`** | <code>{ gridMode: <a href="#gridmode">GridMode</a>; }</code> | - The desired grid mode ('none', '3x3', or '4x4'). |

**Since:** 8.0.0

--------------------


### getGridMode()

```typescript
getGridMode() => Promise<{ gridMode: GridMode; }>
```

Gets the current grid mode of the camera preview overlay.

**Returns:** <code>Promise&lt;{ gridMode: <a href="#gridmode">GridMode</a>; }&gt;</code>

**Since:** 8.0.0

--------------------


### checkPermissions(...)

```typescript
checkPermissions(options?: Pick<PermissionRequestOptions, "disableAudio"> | undefined) => Promise<CameraPermissionStatus>
```

Checks the current camera (and optionally microphone) permission status without prompting the system dialog.

| Param         | Type                                                                                                                          | Description                                                                           |
| ------------- | ----------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------- |
| **`options`** | <code><a href="#pick">Pick</a>&lt;<a href="#permissionrequestoptions">PermissionRequestOptions</a>, 'disableAudio'&gt;</code> | Set `disableAudio` to `false` to also include microphone status (defaults to `true`). |

**Returns:** <code>Promise&lt;<a href="#camerapermissionstatus">CameraPermissionStatus</a>&gt;</code>

**Since:** 8.7.0

--------------------


### requestPermissions(...)

```typescript
requestPermissions(options?: PermissionRequestOptions | undefined) => Promise<CameraPermissionStatus>
```

Requests camera (and optional microphone) permissions. If permissions are already granted or denied,
the current status is returned without prompting. When `showSettingsAlert` is true and permissions are denied,
a platform specific alert guiding the user to the app settings will be presented.

| Param         | Type                                                                          | Description                                           |
| ------------- | ----------------------------------------------------------------------------- | ----------------------------------------------------- |
| **`options`** | <code><a href="#permissionrequestoptions">PermissionRequestOptions</a></code> | - Configuration for the permission request behaviour. |

**Returns:** <code>Promise&lt;<a href="#camerapermissionstatus">CameraPermissionStatus</a>&gt;</code>

**Since:** 8.7.0

--------------------


### getHorizontalFov()

```typescript
getHorizontalFov() => Promise<{ result: number; }>
```

Gets the horizontal field of view (FoV) for the active camera.
Note: This can be an estimate on some devices.

**Returns:** <code>Promise&lt;{ result: number; }&gt;</code>

**Since:** 0.0.1

--------------------


### getSupportedPictureSizes()

```typescript
getSupportedPictureSizes() => Promise<{ supportedPictureSizes: SupportedPictureSizes[]; }>
```

Gets the supported picture sizes for all cameras.

**Returns:** <code>Promise&lt;{ supportedPictureSizes: SupportedPictureSizes[]; }&gt;</code>

**Since:** 7.4.0

--------------------


### setFlashMode(...)

```typescript
setFlashMode(options: { flashMode: CameraPreviewFlashMode | string; }) => Promise<void>
```

Sets the flash mode for the active camera.

| Param         | Type                                | Description               |
| ------------- | ----------------------------------- | ------------------------- |
| **`options`** | <code>{ flashMode: string; }</code> | - The desired flash mode. |

**Since:** 0.0.1

--------------------


### flip()

```typescript
flip() => Promise<void>
```

Toggles between the front and rear cameras.

**Since:** 0.0.1

--------------------


### setOpacity(...)

```typescript
setOpacity(options: CameraOpacityOptions) => Promise<void>
```

Sets the opacity of the camera preview.

| Param         | Type                                                                  | Description            |
| ------------- | --------------------------------------------------------------------- | ---------------------- |
| **`options`** | <code><a href="#cameraopacityoptions">CameraOpacityOptions</a></code> | - The opacity options. |

**Since:** 0.0.1

--------------------


### stopRecordVideo()

```typescript
stopRecordVideo() => Promise<RecordingFinishedEvent>
```

Stops an ongoing video recording.

**Returns:** <code>Promise&lt;<a href="#recordingfinishedevent">RecordingFinishedEvent</a>&gt;</code>

**Since:** 0.0.1

--------------------


### startRecordVideo(...)

```typescript
startRecordVideo(options: CameraPreviewOptions) => Promise<void>
```

Starts recording a video.

Supports `frameRate`, `videoCodec`, `videoBitrate`, `videoStabilizationMode`, `maxDuration`, `maxFileSize`, `disableAudio`, `allowHapticsAndSystemSoundsDuringRecording`, `mirrorFrontCamera`, and `rotation` on each call.

| Param         | Type                                                                  | Description                        |
| ------------- | --------------------------------------------------------------------- | ---------------------------------- |
| **`options`** | <code><a href="#camerapreviewoptions">CameraPreviewOptions</a></code> | - The options for video recording. |

**Since:** 0.0.1

--------------------


### setVideoQuality(...)

```typescript
setVideoQuality(options: { quality: VideoQuality; }) => Promise<void>
```

Sets the video recording quality for the active camera session.

| Param         | Type                                                                | Description                  |
| ------------- | ------------------------------------------------------------------- | ---------------------------- |
| **`options`** | <code>{ quality: <a href="#videoquality">VideoQuality</a>; }</code> | - The desired video quality. |

**Since:** 8.5.0

--------------------


### getVideoQuality()

```typescript
getVideoQuality() => Promise<{ quality: VideoQuality; }>
```

Gets the current video recording quality.

**Returns:** <code>Promise&lt;{ quality: <a href="#videoquality">VideoQuality</a>; }&gt;</code>

**Since:** 8.5.0

--------------------


### getSupportedVideoQualities()

```typescript
getSupportedVideoQualities() => Promise<{ qualities: VideoQuality[]; }>
```

Returns the video qualities supported by the active camera.

**Returns:** <code>Promise&lt;{ qualities: VideoQuality[]; }&gt;</code>

**Since:** 8.5.0

--------------------


### setVideoCodec(...)

```typescript
setVideoCodec(options: { codec: VideoCodec; }) => Promise<void>
```

Sets the video codec used when recording.

| Param         | Type                                                          | Description          |
| ------------- | ------------------------------------------------------------- | -------------------- |
| **`options`** | <code>{ codec: <a href="#videocodec">VideoCodec</a>; }</code> | - The desired codec. |

**Since:** 8.5.0

--------------------


### getVideoCodec()

```typescript
getVideoCodec() => Promise<{ codec: VideoCodec; }>
```

Gets the current video codec used for recording.

**Returns:** <code>Promise&lt;{ codec: <a href="#videocodec">VideoCodec</a>; }&gt;</code>

**Since:** 8.5.0

--------------------


### getSupportedVideoCodecs()

```typescript
getSupportedVideoCodecs() => Promise<{ codecs: VideoCodec[]; }>
```

Returns the video codecs supported by the active camera.

**Returns:** <code>Promise&lt;{ codecs: VideoCodec[]; }&gt;</code>

**Since:** 8.5.0

--------------------


### isVideoStabilizationSupported()

```typescript
isVideoStabilizationSupported() => Promise<{ supported: boolean; }>
```

Checks whether video stabilization is supported by the active camera.

**Returns:** <code>Promise&lt;{ supported: boolean; }&gt;</code>

**Since:** 8.5.2

--------------------


### getSupportedVideoStabilizationModes()

```typescript
getSupportedVideoStabilizationModes() => Promise<{ modes: VideoStabilizationMode[]; }>
```

Returns the video stabilization modes supported by the active camera.

**Returns:** <code>Promise&lt;{ modes: VideoStabilizationMode[]; }&gt;</code>

**Since:** 8.5.2

--------------------


### getVideoStabilizationMode()

```typescript
getVideoStabilizationMode() => Promise<{ mode: VideoStabilizationMode; }>
```

Gets the current video stabilization mode.

**Returns:** <code>Promise&lt;{ mode: <a href="#videostabilizationmode">VideoStabilizationMode</a>; }&gt;</code>

**Since:** 8.5.2

--------------------


### setVideoStabilizationMode(...)

```typescript
setVideoStabilizationMode(options: { mode: VideoStabilizationMode; }) => Promise<void>
```

Sets the video stabilization mode for recording.
Cannot be changed while a recording is in progress.
You can also pass `videoStabilizationMode` in `startRecordVideo()` options.

| Param         | Type                                                                                 | Description                       |
| ------------- | ------------------------------------------------------------------------------------ | --------------------------------- |
| **`options`** | <code>{ mode: <a href="#videostabilizationmode">VideoStabilizationMode</a>; }</code> | - The desired stabilization mode. |

**Since:** 8.5.2

--------------------


### isRunning()

```typescript
isRunning() => Promise<{ isRunning: boolean; }>
```

Checks if the camera preview is currently running.

**Returns:** <code>Promise&lt;{ isRunning: boolean; }&gt;</code>

**Since:** 7.5.0

--------------------


### getAvailableDevices()

```typescript
getAvailableDevices() => Promise<{ devices: CameraDevice[]; }>
```

Gets all available camera devices.

**Returns:** <code>Promise&lt;{ devices: CameraDevice[]; }&gt;</code>

**Since:** 7.5.0

--------------------


### getZoom()

```typescript
getZoom() => Promise<{ min: number; max: number; current: number; lens: LensInfo; }>
```

Gets the current zoom state, including min/max and current lens info.

**Returns:** <code>Promise&lt;{ min: number; max: number; current: number; lens: <a href="#lensinfo">LensInfo</a>; }&gt;</code>

**Since:** 7.5.0

--------------------


### getZoomButtonValues()

```typescript
getZoomButtonValues() => Promise<{ values: number[]; }>
```

Returns zoom button values for quick switching.
- iOS/Android: includes 0.5 if ultra-wide available; 1 and 2 if wide available; 3 if telephoto available
- Web: unsupported

**Returns:** <code>Promise&lt;{ values: number[]; }&gt;</code>

**Since:** 7.5.0

--------------------


### setZoom(...)

```typescript
setZoom(options: { level: number; ramp?: boolean; autoFocus?: boolean; }) => Promise<void>
```

Sets the zoom level of the camera.

| Param         | Type                                                                 | Description                                                                         |
| ------------- | -------------------------------------------------------------------- | ----------------------------------------------------------------------------------- |
| **`options`** | <code>{ level: number; ramp?: boolean; autoFocus?: boolean; }</code> | - The desired zoom level. `ramp` is currently unused. `autoFocus` defaults to true. |

**Since:** 7.5.0

--------------------


### getFlashMode()

```typescript
getFlashMode() => Promise<{ flashMode: FlashMode; }>
```

Gets the current flash mode.

**Returns:** <code>Promise&lt;{ flashMode: <a href="#camerapreviewflashmode">CameraPreviewFlashMode</a>; }&gt;</code>

**Since:** 7.5.0

--------------------


### removeAllListeners()

```typescript
removeAllListeners() => Promise<void>
```

Removes all registered listeners.

**Since:** 7.5.0

--------------------


### setDeviceId(...)

```typescript
setDeviceId(options: { deviceId: string; }) => Promise<void>
```

Switches the active camera to the one with the specified `deviceId`.

| Param         | Type                               | Description                          |
| ------------- | ---------------------------------- | ------------------------------------ |
| **`options`** | <code>{ deviceId: string; }</code> | - The ID of the device to switch to. |

**Since:** 7.5.0

--------------------


### getDeviceId()

```typescript
getDeviceId() => Promise<{ deviceId: string; }>
```

Gets the ID of the camera device that is currently bound.
On Android, if a physical-lens request falls back to a logical camera, this returns the bound logical camera ID.

**Returns:** <code>Promise&lt;{ deviceId: string; }&gt;</code>

**Since:** 7.5.0

--------------------


### getPreviewSize()

```typescript
getPreviewSize() => Promise<{ x: number; y: number; width: number; height: number; }>
```

Gets the current visible camera preview bounds in web-view coordinates.

With `aspectMode: 'contain'`, this is the letterboxed camera image rect inside the
preview container (not the full container when bars are shown). With `aspectMode: 'cover'`,
this matches the preview container bounds on both platforms.

**Returns:** <code>Promise&lt;{ x: number; y: number; width: number; height: number; }&gt;</code>

**Since:** 7.5.0

--------------------


### setPreviewSize(...)

```typescript
setPreviewSize(options: { x?: number; y?: number; width: number; height: number; }) => Promise<{ width: number; height: number; x: number; y: number; }>
```

Sets the preview size and position.

| Param         | Type                                                                    | Description                      |
| ------------- | ----------------------------------------------------------------------- | -------------------------------- |
| **`options`** | <code>{ x?: number; y?: number; width: number; height: number; }</code> | The new position and dimensions. |

**Returns:** <code>Promise&lt;{ width: number; height: number; x: number; y: number; }&gt;</code>

**Since:** 7.5.0

--------------------


### setFocus(...)

```typescript
setFocus(options: { x: number; y: number; }) => Promise<void>
```

Sets the camera focus to a specific point in the preview.

Note: The plugin does not attach any native tap-to-focus gesture handlers. Handle taps in
your HTML/JS (e.g., on the overlaying UI), then pass normalized coordinates here.

| Param         | Type                                   | Description          |
| ------------- | -------------------------------------- | -------------------- |
| **`options`** | <code>{ x: number; y: number; }</code> | - The focus options. |

**Since:** 7.5.0

--------------------


### addListener('screenResize', ...)

```typescript
addListener(eventName: 'screenResize', listenerFunc: (data: { width: number; height: number; x: number; y: number; }) => void) => Promise<PluginListenerHandle>
```

Adds a listener for screen resize events.

| Param              | Type                                                                                     | Description                                         |
| ------------------ | ---------------------------------------------------------------------------------------- | --------------------------------------------------- |
| **`eventName`**    | <code>'screenResize'</code>                                                              | - The event name to listen for.                     |
| **`listenerFunc`** | <code>(data: { width: number; height: number; x: number; y: number; }) =&gt; void</code> | - The function to call when the event is triggered. |

**Returns:** <code>Promise&lt;<a href="#pluginlistenerhandle">PluginListenerHandle</a>&gt;</code>

**Since:** 7.5.0

--------------------


### addListener('orientationChange', ...)

```typescript
addListener(eventName: 'orientationChange', listenerFunc: (data: { orientation: DeviceOrientation; }) => void) => Promise<PluginListenerHandle>
```

Adds a listener for orientation change events.

| Param              | Type                                                                                                 | Description                                         |
| ------------------ | ---------------------------------------------------------------------------------------------------- | --------------------------------------------------- |
| **`eventName`**    | <code>'orientationChange'</code>                                                                     | - The event name to listen for.                     |
| **`listenerFunc`** | <code>(data: { orientation: <a href="#deviceorientation">DeviceOrientation</a>; }) =&gt; void</code> | - The function to call when the event is triggered. |

**Returns:** <code>Promise&lt;<a href="#pluginlistenerhandle">PluginListenerHandle</a>&gt;</code>

**Since:** 7.5.0

--------------------


### addListener('barcodeScanned', ...)

```typescript
addListener(eventName: 'barcodeScanned', listenerFunc: (data: BarcodeScannedEvent) => void) => Promise<PluginListenerHandle>
```

Adds a listener for barcode scan results.

| Param              | Type                                                                                   |
| ------------------ | -------------------------------------------------------------------------------------- |
| **`eventName`**    | <code>'barcodeScanned'</code>                                                          |
| **`listenerFunc`** | <code>(data: <a href="#barcodescannedevent">BarcodeScannedEvent</a>) =&gt; void</code> |

**Returns:** <code>Promise&lt;<a href="#pluginlistenerhandle">PluginListenerHandle</a>&gt;</code>

**Since:** 8.8.0

--------------------


### addListener('barcodeScanError', ...)

```typescript
addListener(eventName: 'barcodeScanError', listenerFunc: (data: BarcodeScanErrorEvent) => void) => Promise<PluginListenerHandle>
```

Adds a listener for non-fatal barcode scanner errors.

| Param              | Type                                                                                       |
| ------------------ | ------------------------------------------------------------------------------------------ |
| **`eventName`**    | <code>'barcodeScanError'</code>                                                            |
| **`listenerFunc`** | <code>(data: <a href="#barcodescanerrorevent">BarcodeScanErrorEvent</a>) =&gt; void</code> |

**Returns:** <code>Promise&lt;<a href="#pluginlistenerhandle">PluginListenerHandle</a>&gt;</code>

**Since:** 8.8.0

--------------------


### addListener('recordingFinished', ...)

```typescript
addListener(eventName: 'recordingFinished', listenerFunc: (data: RecordingFinishedEvent) => void) => Promise<PluginListenerHandle>
```

Adds a listener fired when a video recording finishes natively, including automatic stops.

| Param              | Type                                                                                         |
| ------------------ | -------------------------------------------------------------------------------------------- |
| **`eventName`**    | <code>'recordingFinished'</code>                                                             |
| **`listenerFunc`** | <code>(data: <a href="#recordingfinishedevent">RecordingFinishedEvent</a>) =&gt; void</code> |

**Returns:** <code>Promise&lt;<a href="#pluginlistenerhandle">PluginListenerHandle</a>&gt;</code>

**Since:** 8.4.7

--------------------


### addListener('cameraInterrupted', ...)

```typescript
addListener(eventName: 'cameraInterrupted', listenerFunc: (data: CameraInterruptedEvent) => void) => Promise<PluginListenerHandle>
```

Adds a listener for capture session interruptions (for example an active phone call).

| Param              | Type                                                                                         |
| ------------------ | -------------------------------------------------------------------------------------------- |
| **`eventName`**    | <code>'cameraInterrupted'</code>                                                             |
| **`listenerFunc`** | <code>(data: <a href="#camerainterruptedevent">CameraInterruptedEvent</a>) =&gt; void</code> |

**Returns:** <code>Promise&lt;<a href="#pluginlistenerhandle">PluginListenerHandle</a>&gt;</code>

**Since:** 8.11.7

--------------------


### addListener('cameraInterruptionEnded', ...)

```typescript
addListener(eventName: 'cameraInterruptionEnded', listenerFunc: () => void) => Promise<PluginListenerHandle>
```

Adds a listener fired when a capture session interruption ends.
Native recovery may still be restarting the session; wait for preview frames before assuming the stream is live.

| Param              | Type                                   |
| ------------------ | -------------------------------------- |
| **`eventName`**    | <code>'cameraInterruptionEnded'</code> |
| **`listenerFunc`** | <code>() =&gt; void</code>             |

**Returns:** <code>Promise&lt;<a href="#pluginlistenerhandle">PluginListenerHandle</a>&gt;</code>

**Since:** 8.11.7

--------------------


### deleteFile(...)

```typescript
deleteFile(options: { path: string; }) => Promise<{ success: boolean; }>
```

Deletes a file at the given absolute path on the device.
Use this to quickly clean up temporary images created with `storeToFile`.
On web, this is not supported and will throw.

| Param         | Type                           |
| ------------- | ------------------------------ |
| **`options`** | <code>{ path: string; }</code> |

**Returns:** <code>Promise&lt;{ success: boolean; }&gt;</code>

**Since:** 7.5.0

--------------------


### getSafeAreaInsets()

```typescript
getSafeAreaInsets() => Promise<SafeAreaInsets>
```

Gets the safe area insets for devices.
Returns the orientation-aware notch/camera cutout inset and the current orientation.
In portrait mode: returns top inset (notch at top).
In landscape mode: returns left inset (notch moved to side).
This specifically targets the cutout area (notch, punch hole, etc.) that all modern phones have.

Android: Values returned in dp (logical pixels).
iOS: Values returned in physical pixels, excluding status bar (only pure notch/cutout size).

**Returns:** <code>Promise&lt;<a href="#safeareainsets">SafeAreaInsets</a>&gt;</code>

--------------------


### getOrientation()

```typescript
getOrientation() => Promise<{ orientation: DeviceOrientation; }>
```

Gets the current device orientation in a cross-platform format.

**Returns:** <code>Promise&lt;{ orientation: <a href="#deviceorientation">DeviceOrientation</a>; }&gt;</code>

**Since:** 7.5.0

--------------------


### getExposureModes()

```typescript
getExposureModes() => Promise<{ modes: ExposureMode[]; }>
```

Returns the exposure modes supported by the active camera.
Modes can include: 'locked', 'auto', 'continuous', 'custom'.

**Returns:** <code>Promise&lt;{ modes: ExposureMode[]; }&gt;</code>

--------------------


### getExposureMode()

```typescript
getExposureMode() => Promise<{ mode: ExposureMode; }>
```

Returns the current exposure mode.

**Returns:** <code>Promise&lt;{ mode: <a href="#exposuremode">ExposureMode</a>; }&gt;</code>

--------------------


### setExposureMode(...)

```typescript
setExposureMode(options: { mode: ExposureMode; }) => Promise<void>
```

Sets the exposure mode.

| Param         | Type                                                             |
| ------------- | ---------------------------------------------------------------- |
| **`options`** | <code>{ mode: <a href="#exposuremode">ExposureMode</a>; }</code> |

--------------------


### getExposureCompensationRange()

```typescript
getExposureCompensationRange() => Promise<{ min: number; max: number; step: number; }>
```

Returns the exposure compensation (EV bias) supported range.

**Returns:** <code>Promise&lt;{ min: number; max: number; step: number; }&gt;</code>

--------------------


### getExposureCompensation()

```typescript
getExposureCompensation() => Promise<{ value: number; }>
```

Returns the current exposure compensation (EV bias).

**Returns:** <code>Promise&lt;{ value: number; }&gt;</code>

--------------------


### setExposureCompensation(...)

```typescript
setExposureCompensation(options: { value: number; }) => Promise<void>
```

Sets the exposure compensation (EV bias). Value will be clamped to range.

| Param         | Type                            |
| ------------- | ------------------------------- |
| **`options`** | <code>{ value: number; }</code> |

--------------------


### getWhiteBalanceModes()

```typescript
getWhiteBalanceModes() => Promise<{ modes: WhiteBalanceMode[]; }>
```

Returns the white-balance modes supported by the active camera.
Modes can include: 'AUTO', 'LOCK', 'CONTINUOUS'. `CUSTOM` is not listed
until manual gains support is implemented.

**Returns:** <code>Promise&lt;{ modes: WhiteBalanceMode[]; }&gt;</code>

--------------------


### getWhiteBalanceMode()

```typescript
getWhiteBalanceMode() => Promise<{ mode: WhiteBalanceMode; }>
```

Returns the current white-balance mode.

**Returns:** <code>Promise&lt;{ mode: <a href="#whitebalancemode">WhiteBalanceMode</a>; }&gt;</code>

--------------------


### setWhiteBalanceMode(...)

```typescript
setWhiteBalanceMode(options: { mode: WhiteBalanceMode; }) => Promise<void>
```

Sets the white-balance mode. `CONTINUOUS` keeps auto white balance running
(recommended; avoids a warm/yellow cast), `LOCK` freezes the current gains,
`AUTO` performs a one-time adjustment. `CUSTOM` is reserved and rejected
until manual gains support is implemented.

| Param         | Type                                                                     |
| ------------- | ------------------------------------------------------------------------ |
| **`options`** | <code>{ mode: <a href="#whitebalancemode">WhiteBalanceMode</a>; }</code> |

--------------------


### getSupportedVideoFrameRates()

```typescript
getSupportedVideoFrameRates() => Promise<{ frameRates: number[]; }>
```

Lists the video frame rates supported by the active camera for the current format.
Supported values depend on the selected camera, lens, and video quality.

**Returns:** <code>Promise&lt;{ frameRates: number[]; }&gt;</code>

**Since:** 8.6.0

--------------------


### getVideoFrameRate()

```typescript
getVideoFrameRate() => Promise<{ frameRate: number; }>
```

Returns the configured video frame rate for the active camera.
On Android the actual recording frame rate can still vary in low light or under thermal pressure.

**Returns:** <code>Promise&lt;{ frameRate: number; }&gt;</code>

**Since:** 8.6.0

--------------------


### setVideoFrameRate(...)

```typescript
setVideoFrameRate(options: { frameRate: number; }) => Promise<void>
```

Sets the target video frame rate for the active camera session.
Prefer passing `frameRate` to `startRecordVideo()` when starting a recording.
Rejects unsupported values with a clear error.

| Param         | Type                                |
| ------------- | ----------------------------------- |
| **`options`** | <code>{ frameRate: number; }</code> |

**Since:** 8.6.0

--------------------


### getPluginVersion()

```typescript
getPluginVersion() => Promise<{ version: string; }>
```

Get the native Capacitor plugin version

**Returns:** <code>Promise&lt;{ version: string; }&gt;</code>

--------------------


### Interfaces


#### CameraPreviewOptions

Defines the configuration options for starting the camera preview.

| Prop                                             | Type                                                                               | Description                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                             | Default                       | Since  |
| ------------------------------------------------ | ---------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ----------------------------- | ------ |
| **`parent`**                                     | <code>string</code>                                                                | The parent element to attach the video preview to.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                      |                               |        |
| **`className`**                                  | <code>string</code>                                                                | A CSS class name to add to the preview element.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                         |                               |        |
| **`width`**                                      | <code>number</code>                                                                | The width of the preview in pixels. Defaults to the screen width.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                       |                               |        |
| **`height`**                                     | <code>number</code>                                                                | The height of the preview in pixels. Defaults to the screen height.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                     |                               |        |
| **`x`**                                          | <code>number</code>                                                                | The horizontal origin of the preview, in pixels.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                        |                               |        |
| **`y`**                                          | <code>number</code>                                                                | The vertical origin of the preview, in pixels.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                          |                               |        |
| **`aspectRatio`**                                | <code><a href="#camerapreviewaspectratio">CameraPreviewAspectRatio</a></code>      | The aspect ratio of the camera preview, '4:3' or '16:9' or 'fill'. Cannot be set if width or height is provided, otherwise the call will be rejected. Use setPreviewSize to adjust size after starting.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 |                               | 2.0.0  |
| **`aspectMode`**                                 | <code>'cover' \| 'contain'</code>                                                  | Controls how the camera preview fills the available space. - 'contain': Fits the entire preview within the space, may show letterboxing (default). - 'cover': Fills the entire space, may crop edges of the preview.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                    | <code>"contain"</code>        |        |
| **`gridMode`**                                   | <code><a href="#gridmode">GridMode</a></code>                                      | The grid overlay to display on the camera preview.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                      | <code>"none"</code>           | 2.1.0  |
| **`includeSafeAreaInsets`**                      | <code>boolean</code>                                                               | Adjusts the y-position to account for safe areas (e.g., notches).                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                       | <code>false</code>            |        |
| **`toBack`**                                     | <code>boolean</code>                                                               | If true, places the preview behind the webview.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                         | <code>true</code>             |        |
| **`paddingBottom`**                              | <code>number</code>                                                                | Bottom padding for the preview, in pixels.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                              |                               |        |
| **`rotateWhenOrientationChanged`**               | <code>boolean</code>                                                               | Whether to rotate the preview when the device orientation changes.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                      | <code>true</code>             |        |
| **`position`**                                   | <code>string</code>                                                                | The camera to use.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                      | <code>"rear"</code>           |        |
| **`storeToFile`**                                | <code>boolean</code>                                                               | If true, saves the captured image to a file and returns the file path. If false, returns a base64 encoded string.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                       | <code>false</code>            |        |
| **`disableExifHeaderStripping`**                 | <code>boolean</code>                                                               | If true, prevents the plugin from rotating the image based on EXIF data.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                | <code>false</code>            |        |
| **`disableAudio`**                               | <code>boolean</code>                                                               | If true, disables the audio stream, preventing audio permission requests.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               | <code>true</code>             |        |
| **`lockAndroidOrientation`**                     | <code>boolean</code>                                                               | If true, locks the device orientation while the camera is active.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                       | <code>false</code>            |        |
| **`enableOpacity`**                              | <code>boolean</code>                                                               | If true, allows the camera preview's opacity to be changed.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                             | <code>false</code>            |        |
| **`disableFocusIndicator`**                      | <code>boolean</code>                                                               | If true, disables the visual focus indicator when tapping to focus.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                     | <code>false</code>            |        |
| **`deviceId`**                                   | <code>string</code>                                                                | The `deviceId` of the camera to use. If provided, `position` is ignored.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                |                               |        |
| **`enablePhysicalDeviceSelection`**              | <code>boolean</code>                                                               | On Android, attempts to bind a physical camera directly when `deviceId` refers to a physical lens. Disabled by default because OEM support is inconsistent; when false, Android keeps the current logical-camera fallback behavior.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                     | <code>false</code>            |        |
| **`initialZoomLevel`**                           | <code>number</code>                                                                | The initial zoom level when starting the camera preview. If the requested zoom level is not available, the native plugin will reject.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                   | <code>1.0</code>              | 2.2.0  |
| **`positioning`**                                | <code><a href="#camerapositioning">CameraPositioning</a></code>                    | The vertical positioning of the camera preview.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                         | <code>"center"</code>         | 2.3.0  |
| **`enableVideoMode`**                            | <code>boolean</code>                                                               | If true, enables video capture capabilities when the camera starts.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                     | <code>false</code>            | 7.11.0 |
| **`captureResolution`**                          | <code><a href="#cameracaptureresolution">CameraCaptureResolution</a></code>        | Sets the still-capture sensor resolution cap at session start. Preview resolution is unchanged. The shared ViewPort crop from the preview still applies to captures. On Android this binds the `ImageCapture` use case to the requested size. On iOS 16+ this sets `AVCapturePhotoSettings.maxPhotoDimensions` (and disables high-resolution photo capture when capped) to the largest supported sensor size at or below the requested cap. When the active format exposes no supported size under the cap, iOS uses the smallest supported `maxPhotoDimensions` entry (same fallback as Android) so `start()` never assigns an unsupported dimension. On iOS 15, `start()` rejects this option. When omitted, capture uses the highest resolution supported by the active camera (same as versions before 8.11.10 on Android, and the format default on iOS). Set this to cap capture size for faster shots on high-megapixel sensors, for example `{ width: 1920, height: 1080 }` or `{ width: 1600, height: 1200 }`. |                               | 8.12.0 |
| **`force`**                                      | <code>boolean</code>                                                               | If true, forces the camera to start/restart even if it's already running or busy. This will kill the current camera session and start a new one, ignoring all state checks.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                             | <code>false</code>            |        |
| **`videoQuality`**                               | <code><a href="#videoquality">VideoQuality</a></code>                              | Sets the quality of video for recording. Options: 'low', 'medium', 'high', '2160p', '1080p', '720p', '480p', '4:3'                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                      | <code>"high"</code>           |        |
| **`maxDuration`**                                | <code>number</code>                                                                | Maximum recording duration in seconds. Recording stops automatically when reached.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                      |                               |        |
| **`maxFileSize`**                                | <code>number</code>                                                                | Maximum recording file size in bytes. Recording stops automatically when reached.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                       |                               |        |
| **`videoCodec`**                                 | <code><a href="#videocodec">VideoCodec</a></code>                                  | Preferred video codec for recording.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                    | <code>"avc1"</code>           |        |
| **`frameRate`**                                  | <code>number</code>                                                                | Target video frame rate in frames per second. Applied when recording starts. Use `getSupportedVideoFrameRates()` to list supported values.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                              |                               | 8.6.0  |
| **`videoBitrate`**                               | <code>number</code>                                                                | Target video encoding bitrate in bits per second for recording. When omitted, the platform encoder chooses its default bitrate.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                         | <code>platform default</code> | 8.13.0 |
| **`videoStabilizationMode`**                     | <code><a href="#videostabilizationmode">VideoStabilizationMode</a></code>          | Preferred video stabilization mode for recording.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                       | <code>"off"</code>            |        |
| **`allowHapticsAndSystemSoundsDuringRecording`** | <code>boolean</code>                                                               | When `true`, allows haptic feedback and system sounds while recording video with audio. iOS suppresses haptics during audio input recording unless this is enabled. Requires `disableAudio: false`.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                     | <code>false</code>            | 8.8.0  |
| **`mirrorFrontCamera`**                          | <code>boolean</code>                                                               | When `true` and the front camera is active, mirrors the recorded video file so it matches the selfie-style preview (text and gestures are not reversed). Does not affect the live preview. Defaults to `false` to preserve existing behavior.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                           | <code>false</code>            | 8.10.0 |
| **`rotation`**                                   | <code><a href="#capturerotationdegrees">CaptureRotationDegrees</a></code>          | Explicit clockwise rotation for the recorded video file in degrees. Bypasses the native accelerometer resolver for this recording. Same semantics as `rotation` on `capture()`. Ignored on web (browser handles orientation from the `MediaStream`).                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                    |                               |        |
| **`barcodeScanner`**                             | <code>boolean \| <a href="#barcodescanneroptions">BarcodeScannerOptions</a></code> | Starts barcode scanning together with the camera preview. Set to `true` or pass options to scan all supported formats. Omit this option to keep barcode scanning disabled at startup.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                   |                               | 8.8.0  |


#### CameraCaptureResolution

Target still-capture resolution for still captures on Android and iOS.

Width and height define the resolution strategy target. The plugin also filters out
supported capture sizes whose long edge exceeds `max(width, height)`.

| Prop         | Type                | Description              |
| ------------ | ------------------- | ------------------------ |
| **`width`**  | <code>number</code> | Target width in pixels.  |
| **`height`** | <code>number</code> | Target height in pixels. |


#### BarcodeScannerOptions

| Prop                    | Type                                | Description                                                                                                                               | Default          |
| ----------------------- | ----------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------- | ---------------- |
| **`formats`**           | <code>BarcodeScannerFormat[]</code> | Restricts detection to the given formats. Leaving this empty scans all supported formats. Restricting formats can improve scanning speed. |                  |
| **`detectionInterval`** | <code>number</code>                 | Minimum delay between native scan attempts in milliseconds. Lower values scan more often but use more CPU.                                | <code>500</code> |


#### ExifData

Represents EXIF data extracted from an image.


#### CameraPreviewPictureOptions

Defines the options for capturing a picture.

| Prop                             | Type                                                                      | Description                                                                                                                                                                                                                                                                                                                                                                                                                                                                                | Default               | Since  |
| -------------------------------- | ------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | --------------------- | ------ |
| **`height`**                     | <code>number</code>                                                       | The maximum height of the picture in pixels. The image will be resized to fit within this height while maintaining aspect ratio. If not specified the captured image will match the preview's visible area.                                                                                                                                                                                                                                                                                |                       |        |
| **`width`**                      | <code>number</code>                                                       | The maximum width of the picture in pixels. The image will be resized to fit within this width while maintaining aspect ratio. If not specified the captured image will match the preview's visible area.                                                                                                                                                                                                                                                                                  |                       |        |
| **`quality`**                    | <code>number</code>                                                       | The quality of the captured image, from 0 to 100. Does not apply to `png` format.                                                                                                                                                                                                                                                                                                                                                                                                          | <code>85</code>       |        |
| **`format`**                     | <code><a href="#pictureformat">PictureFormat</a></code>                   | The format of the captured image.                                                                                                                                                                                                                                                                                                                                                                                                                                                          | <code>"jpeg"</code>   |        |
| **`saveToGallery`**              | <code>boolean</code>                                                      | If true, the captured image will be saved to the user's gallery.                                                                                                                                                                                                                                                                                                                                                                                                                           | <code>false</code>    | 7.5.0  |
| **`withExifLocation`**           | <code>boolean</code>                                                      | If true, the plugin will attempt to add GPS location data to the image's EXIF metadata. This may prompt the user for location permissions.                                                                                                                                                                                                                                                                                                                                                 | <code>false</code>    | 7.6.0  |
| **`embedTimestamp`**             | <code>boolean</code>                                                      | If true, the plugin will embed a timestamp in the top-right corner of the image.                                                                                                                                                                                                                                                                                                                                                                                                           | <code>false</code>    | 7.17.0 |
| **`embedLocation`**              | <code>boolean</code>                                                      | If true, the plugin will embed the current location in the top-right corner of the image. Requires `withExifLocation` to be enabled.                                                                                                                                                                                                                                                                                                                                                       | <code>false</code>    | 7.18.0 |
| **`photoQualityPrioritization`** | <code>'speed' \| 'balanced' \| 'quality'</code>                           | Sets the priority for photo quality vs. capture speed. - "speed": Prioritizes faster capture times, may reduce image quality. - "balanced": Aims for a balance between quality and speed. - "quality": Prioritizes image quality, may reduce capture speed. See https://developer.apple.com/documentation/avfoundation/avcapturephotosettings/photoqualityprioritization for details.                                                                                                      | <code>"speed"</code>  | 7.21.0 |
| **`mirrorFrontCamera`**          | <code>boolean</code>                                                      | If true and the front camera is active, horizontally mirror the captured photo so it matches a selfie-style preview. Rear camera captures are never mirrored. Defaults to false to preserve the previous non-mirrored behavior.                                                                                                                                                                                                                                                            | <code>false</code>    | 8.10.0 |
| **`orientation`**                | <code>'preview' \| 'device'</code>                                        | Which orientation to apply to the captured photo. - `"device"`: uses physical device tilt from the accelerometer (default). Preserves landscape captures when the app UI is rotation-locked. - `"preview"`: matches the on-screen preview. Use for WYSIWYG capture, including retakes without stopping the camera.                                                                                                                                                                         | <code>"device"</code> | 8.13.0 |
| **`rotation`**                   | <code><a href="#capturerotationdegrees">CaptureRotationDegrees</a></code> | Explicit clockwise rotation for the output file in degrees. On Android and iOS, bypasses `orientation` and the accelerometer resolver (`90` is landscape with the device top edge to the left, `-90` with the top edge to the right). On web, does not interpret device pose: it rotates the captured `MediaStream` frame clockwise in a canvas (for example `rotation: 90` maps an upright 640x480 frame to 480x640). Web output may not match native capture for the same physical hold. |                       |        |


#### CameraSampleOptions

Defines the options for capturing a sample frame from the camera preview.

| Prop                    | Type                 | Description                                                                                                                                                                                                                     | Default            | Since  |
| ----------------------- | -------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------ | ------ |
| **`quality`**           | <code>number</code>  | The quality of the captured sample, from 0 to 100.                                                                                                                                                                              | <code>85</code>    |        |
| **`mirrorFrontCamera`** | <code>boolean</code> | If true and the front camera is active, horizontally mirror the captured sample so it matches a selfie-style preview. Rear camera samples are never mirrored. Defaults to false to preserve the previous non-mirrored behavior. | <code>false</code> | 8.10.0 |


#### CameraPermissionStatus

| Prop             | Type                                                        |
| ---------------- | ----------------------------------------------------------- |
| **`camera`**     | <code><a href="#permissionstate">PermissionState</a></code> |
| **`microphone`** | <code><a href="#permissionstate">PermissionState</a></code> |


#### PermissionRequestOptions

| Prop                          | Type                 |
| ----------------------------- | -------------------- |
| **`disableAudio`**            | <code>boolean</code> |
| **`showSettingsAlert`**       | <code>boolean</code> |
| **`title`**                   | <code>string</code>  |
| **`message`**                 | <code>string</code>  |
| **`openSettingsButtonTitle`** | <code>string</code>  |
| **`cancelButtonTitle`**       | <code>string</code>  |


#### SupportedPictureSizes

Represents the supported picture sizes for a camera facing a certain direction.

| Prop                        | Type                       | Description                                        |
| --------------------------- | -------------------------- | -------------------------------------------------- |
| **`facing`**                | <code>string</code>        | The camera direction ("front" or "rear").          |
| **`supportedPictureSizes`** | <code>PictureSize[]</code> | A list of supported picture sizes for this camera. |


#### PictureSize

Defines a standard picture size with width and height.

| Prop         | Type                | Description                          |
| ------------ | ------------------- | ------------------------------------ |
| **`width`**  | <code>number</code> | The width of the picture in pixels.  |
| **`height`** | <code>number</code> | The height of the picture in pixels. |


#### CameraOpacityOptions

Defines the options for setting the camera preview's opacity.

| Prop          | Type                | Description                                                                 | Default          |
| ------------- | ------------------- | --------------------------------------------------------------------------- | ---------------- |
| **`opacity`** | <code>number</code> | The opacity percentage, from 0.0 (fully transparent) to 1.0 (fully opaque). | <code>1.0</code> |


#### RecordingFinishedEvent

| Prop                | Type                                                                        | Description                          |
| ------------------- | --------------------------------------------------------------------------- | ------------------------------------ |
| **`videoFilePath`** | <code>string</code>                                                         | The path to the recorded video file. |
| **`reason`**        | <code><a href="#recordingfinishedreason">RecordingFinishedReason</a></code> | Why the recording stopped.           |


#### CameraDevice

Represents a physical camera on the device (e.g., the front-facing camera).

| Prop            | Type                                                      | Description                                                                               |
| --------------- | --------------------------------------------------------- | ----------------------------------------------------------------------------------------- |
| **`deviceId`**  | <code>string</code>                                       | A unique identifier for the camera device.                                                |
| **`label`**     | <code>string</code>                                       | A human-readable name for the camera device.                                              |
| **`position`**  | <code><a href="#cameraposition">CameraPosition</a></code> | The physical position of the camera on the device.                                        |
| **`lenses`**    | <code>CameraLens[]</code>                                 | A list of all available lenses for this camera device.                                    |
| **`minZoom`**   | <code>number</code>                                       | The overall minimum zoom factor available across all lenses on this device.               |
| **`maxZoom`**   | <code>number</code>                                       | The overall maximum zoom factor available across all lenses on this device.               |
| **`isLogical`** | <code>boolean</code>                                      | Identifies whether the device is a logical camera (composed of multiple physical lenses). |


#### CameraLens

Represents a single camera lens on a device. A {@link <a href="#cameradevice">CameraDevice</a>} can have multiple lenses.

| Prop                | Type                                              | Description                                                                  |
| ------------------- | ------------------------------------------------- | ---------------------------------------------------------------------------- |
| **`label`**         | <code>string</code>                               | A human-readable name for the lens, e.g., "Ultra-Wide".                      |
| **`deviceType`**    | <code><a href="#devicetype">DeviceType</a></code> | The type of the camera lens.                                                 |
| **`focalLength`**   | <code>number</code>                               | The focal length of the lens in millimeters.                                 |
| **`baseZoomRatio`** | <code>number</code>                               | The base zoom factor for this lens (e.g., 0.5 for ultra-wide, 1.0 for wide). |
| **`minZoom`**       | <code>number</code>                               | The minimum zoom factor supported by this specific lens.                     |
| **`maxZoom`**       | <code>number</code>                               | The maximum zoom factor supported by this specific lens.                     |


#### LensInfo

Represents the detailed information of the currently active lens.

| Prop                | Type                                              | Description                                                      |
| ------------------- | ------------------------------------------------- | ---------------------------------------------------------------- |
| **`focalLength`**   | <code>number</code>                               | The focal length of the active lens in millimeters.              |
| **`deviceType`**    | <code><a href="#devicetype">DeviceType</a></code> | The device type of the active lens.                              |
| **`baseZoomRatio`** | <code>number</code>                               | The base zoom ratio of the active lens (e.g., 0.5x, 1.0x).       |
| **`digitalZoom`**   | <code>number</code>                               | The current digital zoom factor applied on top of the base zoom. |


#### PluginListenerHandle

| Prop         | Type                                      |
| ------------ | ----------------------------------------- |
| **`remove`** | <code>() =&gt; Promise&lt;void&gt;</code> |


#### BarcodeScannedEvent

| Prop           | Type                             | Description                              |
| -------------- | -------------------------------- | ---------------------------------------- |
| **`barcodes`** | <code>BarcodeScanResult[]</code> | Barcodes decoded from the current frame. |


#### BarcodeScanResult

| Prop               | Type                                                    | Description                                              |
| ------------------ | ------------------------------------------------------- | -------------------------------------------------------- |
| **`value`**        | <code>string</code>                                     | Decoded barcode value.                                   |
| **`format`**       | <code><a href="#barcodeformat">BarcodeFormat</a></code> | Barcode format.                                          |
| **`displayValue`** | <code>string</code>                                     | Human-readable value when the platform exposes one.      |
| **`rawBytes`**     | <code>string</code>                                     | Base64-encoded raw bytes when the platform exposes them. |


#### BarcodeScanErrorEvent

| Prop          | Type                | Description                   |
| ------------- | ------------------- | ----------------------------- |
| **`message`** | <code>string</code> | Native scanner error message. |


#### CameraInterruptedEvent

Emitted when the native capture session is interrupted (for example during a phone call).

| Prop               | Type                                         | Description                                                                       |
| ------------------ | -------------------------------------------- | --------------------------------------------------------------------------------- |
| **`reason`**       | <code>'runtimeError' \| 'interrupted'</code> | Why the session was interrupted.                                                  |
| **`audioDropped`** | <code>boolean</code>                         | When true, the plugin removed the microphone input and continued with video only. |


#### SafeAreaInsets

Represents safe area insets for devices.
Android: Values are expressed in logical pixels (dp) to match JS layout units.
iOS: Values are expressed in physical pixels and exclude status bar.

| Prop              | Type                | Description                                                                                                                                                                                                                                      |
| ----------------- | ------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| **`orientation`** | <code>number</code> | Current device orientation (1 = portrait, 2 = landscape, 0 = unknown).                                                                                                                                                                           |
| **`top`**         | <code>number</code> | Orientation-aware notch/camera cutout inset (excluding status bar). In portrait mode: returns top inset (notch at top). In landscape mode: returns left inset (notch at side). Android: Value in dp, iOS: Value in pixels (status bar excluded). |


### Type Aliases


#### CameraPreviewAspectRatio

<code>'4:3' | '16:9' | 'fill'</code>


#### GridMode

<code>'none' | '3x3' | '4x4'</code>


#### CameraPosition

<code>'rear' | 'front'</code>


#### CameraPositioning

<code>'center' | 'top' | 'bottom'</code>


#### VideoQuality

<code>'low' | 'medium' | 'high' | '2160p' | '1080p' | '720p' | '480p' | '4:3'</code>


#### VideoCodec

Video codec identifiers used when recording.
- `avc1`: H.264
- `hvc1`: HEVC / H.265

<code>'avc1' | 'hvc1' | 'jpeg' | 'apcn' | 'ap4h'</code>


#### VideoStabilizationMode

Video stabilization modes used when recording.

On Android only `off` and `standard` are supported.
On iOS all listed modes may be available when the device supports video stabilization.

<code>'off' | 'standard' | 'cinematic' | 'cinematicExtended' | 'previewOptimized' | 'cinematicExtendedEnhanced' | 'auto' | 'lowLatency'</code>


#### CaptureRotationDegrees

Clockwise rotation in degrees for capture output.
On Android and iOS, values match accelerometer resolver poses and write media upright for that device hold:
`0` portrait upright, `90` top edge to the left, `-90` top edge to the right, `180` upside-down portrait.
On Android, `0` maps to `Surface.ROTATION_0` (natural device orientation). When set on a call, the orientation
resolver is bypassed on native platforms.
On web (`capture()` only), the same numbers apply clockwise rotation to the browser `MediaStream` frame in a canvas.
Web does not map poses from the device; it cannot guarantee the same upright file as native capture.

<code>0 | 90 | -90 | 180</code>


#### BarcodeScannerFormat

<code>'aztec' | 'codabar' | 'code_39' | 'code_93' | 'code_128' | 'data_matrix' | 'ean_8' | 'ean_13' | 'itf' | 'pdf417' | 'qr_code' | 'upc_a' | 'upc_e'</code>


#### PictureFormat

<code>'jpeg' | 'png'</code>


#### CameraPreviewFlashMode

The available flash modes for the camera.
'torch' is a continuous light mode.

<code>'off' | 'on' | 'auto' | 'torch'</code>


#### PermissionState

<code>'prompt' | 'prompt-with-rationale' | 'granted' | 'denied'</code>


#### Pick

From T, pick a set of properties whose keys are in the union K

<code>{ [P in K]: T[P]; }</code>


#### RecordingFinishedReason

<code>'manual' | 'maxDuration' | 'maxFileSize'</code>


#### FlashMode

<code><a href="#camerapreviewflashmode">CameraPreviewFlashMode</a></code>


#### DeviceOrientation

Canonical device orientation values across platforms.

<code>'portrait' | 'landscape-left' | 'landscape-right' | 'portrait-upside-down' | 'unknown'</code>


#### BarcodeFormat

<code><a href="#barcodescannerformat">BarcodeScannerFormat</a> | 'unknown'</code>


#### ExposureMode

Reusable exposure mode type for cross-platform support.

<code>'AUTO' | 'LOCK' | 'CONTINUOUS' | 'CUSTOM'</code>


#### WhiteBalanceMode

Reusable white-balance mode type for cross-platform support.
`CUSTOM` is reserved for a future manual white-balance gains API and is not
returned by `getWhiteBalanceModes()` until implemented.

<code>'AUTO' | 'LOCK' | 'CONTINUOUS' | 'CUSTOM'</code>


### Enums


#### DeviceType

| Members          | Value                    |
| ---------------- | ------------------------ |
| **`ULTRA_WIDE`** | <code>'ultraWide'</code> |
| **`WIDE_ANGLE`** | <code>'wideAngle'</code> |
| **`TELEPHOTO`**  | <code>'telephoto'</code> |
| **`TRUE_DEPTH`** | <code>'trueDepth'</code> |
| **`DUAL`**       | <code>'dual'</code>      |
| **`DUAL_WIDE`**  | <code>'dualWide'</code>  |
| **`TRIPLE`**     | <code>'triple'</code>    |

</docgen-api>

## Compatibility

| Plugin version | Capacitor compatibility | Maintained |
| -------------- | ----------------------- | ---------- |
| v9.\*.\*       | v9.\*.\*                | ✅          |
| v8.\*.\*       | v8.\*.\*                | On demand   |
| v7.\*.\*       | v7.\*.\*                | ❌          |
| v6.\*.\*       | v6.\*.\*                | ❌          |
| v5.\*.\*       | v5.\*.\*                | ❌          |

> **Note:** The major version of this plugin follows the major version of Capacitor. Use the version that matches your Capacitor installation (e.g., plugin v9 for Capacitor 9). Only the latest major version is actively maintained.

## Migrating from v8 to v9

v9 of `@capgo/camera-preview` targets Capacitor 9. Update Capacitor and this plugin together, then sync the native projects:

```bash
npm install @capacitor/core@^9.0.0 @capacitor/cli@^9.0.0 @capacitor/ios@^9.0.0 @capacitor/android@^9.0.0 @capgo/camera-preview@^9.0.0
npx cap sync
```

Capacitor 9 requires Node.js 24+, iOS 16+ and Android minSdk 26 / compileSdk 37. Follow the official [Capacitor 9 update guide](https://capacitorjs.com/docs/updating/9-0) for the app-side changes.

No plugin API was removed: the JavaScript API of v9 is the same as v8.
