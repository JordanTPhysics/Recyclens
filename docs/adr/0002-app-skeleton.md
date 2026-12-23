# ADR 0002: App skeleton, branding and lint toolchain

- Status: Accepted
- Date: 2026-12-20
- Plan reference: `docs/plan.md` sections 2, 3, 7 and 9 (Phase 3)

## Context

Phase 3 starts the Kotlin Multiplatform app. The plan asks agents to pin library versions that were
current at build time, and to keep the layout in section 3 (`shared`, `androidApp`, `iosApp`). The
product owner asked for a vibrant green theme, playful but readable title and subtitle type similar
to Claro, and a logo of a lens centred in a green recycling symbol.

## Decision

Create the Phase 3 skeleton with the versions below, a shared Compose home screen that shows the
theme and logo, and the lint tools CI already expects (`ktlintCheck` and `detekt`).

Navigation and the map library stay open until their Phase 3 spikes.

### Branding

- **Colour:** Material 3 light and dark schemes built from vibrant greens (`#00E676`, `#00C853`,
  `#76FF03`) on mint and deep-forest surfaces.
- **Type:** Claro is not bundled. Published copies located at build time are marked free for
  personal use only, which is not enough for a store app
  ([fontdiff Claro listing](https://fontdiff.com/font/claro/)). Titles use **Fredoka** and
  subtitles/body use **Nunito**, both from Google Fonts under the SIL Open Font License 1.1
  ([Fredoka OFL](https://github.com/google/fonts/blob/main/ofl/fredoka/OFL.txt),
  [Nunito OFL](https://github.com/google/fonts/blob/main/ofl/nunito/OFL.txt)). Both are rounded,
  readable sans faces in the same spirit as the requested Claro look.
- **Logo:** a camera lens resting in the centre of a green recycling symbol, used as the in-app
  mark, Android launcher icon and iOS app icon. The lens artwork is a Flaticon free icon by ALTOP7.
  The free licence requires attribution in the finished product
  ([Flaticon free licence](https://www.flaticon.com/license/license.pdf),
  [Flaticon terms of use, section 8.1](https://www.flaticon.com/terms-of-use)). The home screen
  shows the credit supplied with the download, as a link:
  [Lens icons created by ALTOP7 - Flaticon](https://www.flaticon.com/free-icons/lens).
  Section 8.3 of the same terms limits use of Flaticon content on a trademark unless the result is
  new and different content; that is a product-owner decision before store listing.

### Deviations

1. **Gradle 9.9.4 instead of 9.9.3.** ADR 0001 recorded 9.9.3. 9.9.4 is the current 9.9 patch and
   includes security fixes ([Gradle 9.9.4 release notes](https://docs.gradle.org/9.9.4/release-notes.html)).
2. **detekt 2.0.0-alpha.8.** The last stable detekt is 1.23.8, built against Kotlin 2.0.21. detekt
   2.0.0-alpha.8 is the current release built against Kotlin 2.5.0, which this app uses
   ([detekt compatibility table](https://detekt.dev/docs/introduction/compatibility/)). The plugin
   id is `dev.detekt`. CI still runs `./gradlew detekt`.
3. **compileSdk 37.2.** `compileSdk = 37` resolves to Android API 37.0. Coil 3.7.0 and Compose
   1.13.0 AAR metadata require compileSdk 37.1 or later. The project compiles against 37.2, the
   current 37.x platform, using AGP's `release(37) { minorApiLevel = 2 }` DSL
   ([CompileSdkSpec](https://developer.android.com/reference/tools/gradle-api/9.6/com/android/build/api/dsl/CompileSdkSpec)).
   `targetSdk` stays 37.
4. **No `composeApp` module.** Older Compose Multiplatform wizards put shared code and the Android
   application in one `composeApp` module. AGP 9 cannot apply `com.android.application` in a
   Kotlin Multiplatform module, so the Android entry point stays in `androidApp` and shared code
   stays in `shared` ([AGP 9 migration](https://kotlinlang.org/docs/multiplatform/multiplatform-project-agp-9-migration.html),
   [new KMP default structure](https://blog.jetbrains.com/kotlin/2026/05/new-kmp-default-structure/)).
   That matches plan section 3. The Gradle root is the repository root so Android Studio can
   import Recyclens and generate APKs or app bundles from `androidApp`. Module sources stay under
   `app/shared` and `app/androidApp`.

## Pinned versions at decision time

Verified on 2026-12-20 and recorded in `app/gradle/libs.versions.toml`.

| Component | Version |
| --- | --- |
| Kotlin | 2.5.0 |
| Compose Multiplatform | 1.13.0 |
| Android Gradle Plugin | 9.5.3 |
| Gradle | 9.9.4 |
| Ktor | 3.6.3 |
| Koin | 4.2.2 |
| SQLDelight | 2.4.1 |
| Coil | 3.7.0 |
| kotlinx.coroutines | 1.11.0 |
| kotlinx.serialization | 1.13.0 |
| AndroidX Activity Compose | 1.13.1 |
| AndroidX Core | 1.20.0 |
| AndroidX Lifecycle | 2.11.1 |
| multiplatform-settings | 1.3.0 |
| ktlint Gradle plugin | 15.0.1 |
| detekt | 2.0.0-alpha.8 |
| compileSdk | 37.2 |
| targetSdk | 37 |
| minSdk | 26 |
| iOS deployment target | 16.0 |

## Consequences

- Open the repository root in Android Studio so it imports `androidApp` and can generate APKs or
  app bundles. The Android debug build and shared unit tests can run on Windows and in
  `ci-app.yml`. The iOS simulator build still needs macOS.
- When detekt 2.0.0 is stable, bump off the alpha in a Dependabot or follow-up PR.
- If a commercial Claro licence is obtained later, swap the title font without changing the theme
  structure.
