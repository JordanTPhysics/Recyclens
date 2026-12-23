# ADR 0003: Camera, permissions and the upload client scaffold

- Status: Accepted
- Date: 2026-12-22
- Plan reference: `docs/plan.md` sections 2, 5, 7 and 9 (Phase 3)

## Context

Phase 3 asks for `expect/actual` camera, location, permissions and image processing, plus Camera
screens with the Scan / Report switch. The backend upload routes exist in `api/openapi.yaml` but
are not implemented yet. The product owner asked for camera capture in both modes, permission
requests for camera, location and notifications, and a client scaffold for the image-processing
uploads.

Navigation is still open (ADR 0002). Push delivery is post-MVP (plan section 9, after the MVP).

## Decision

- Android camera uses CameraX preview and still capture. iOS uses AVFoundation through `UIKitView`.
- Android location uses Fused Location. iOS uses CoreLocation `requestLocation` at 10 m desired
  accuracy.
- Permissions are requested just in time: camera when the camera opens, location when Report mode
  is entered, notifications after the first successful capture. Location and notifications can be
  skipped. A Report can be photographed without a fix; submitting still needs coordinates because
  `POST /v1/reports` requires `lat`, `lng` and `accuracy_m`.
- The Kotlin client is hand-written against `api/openapi.yaml` for multipart upload. Auth tokens
  are not attached yet; that is Phase 4. Failed uploads keep the prepared JPEG and show that the
  processing API is not available.
- Screen changes use in-app state until the navigation spike records a library.

## Pinned versions at decision time

Verified on 2026-12-22 and recorded in `app/gradle/libs.versions.toml`.

| Component | Version | Source |
| --- | --- | --- |
| CameraX | 1.7.0 | [CameraX releases](https://developer.android.com/jetpack/androidx/releases/camera) |
| Play services location | 21.4.0 | [Play services release notes](https://developers.google.com/android/guides/releases) |
| AndroidX ExifInterface | 1.4.2 | [ExifInterface releases](https://developer.android.com/jetpack/androidx/releases/exifinterface) |
| kotlinx-coroutines-play-services | 1.11.0 | Maven Central, matching the pinned coroutines line |

CameraX 1.8.0-alpha01 was current as a preview on 2026-12-16 and is not used.

## Consequences

- Debug Android builds allow cleartext HTTP so the emulator can reach `http://10.0.2.2:8080`.
- iOS builds on this Windows workspace cannot be compiled here; CI on macOS still builds the
  simulator app.
- Notification permission is requested, but the app does not register a push token until that
  post-MVP work starts.
