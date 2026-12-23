# Project Plan: Reuse & Rubbish Reporting App (KMP + Java + MySQL)

Dec 6, 2026 · @Musa

## 1. Product summary and MVP scope

The MVP is a cross-platform (iOS + Android) app with two camera modes: **Scan** turns a photo of an everyday object into reuse, repair and value insights, and **Report** logs a fly-tipping location that other users can see on a map. Working title: **Recyclens**.

**Scan mode.** The user photographs an object. The server returns what it is, its condition, its materials, an estimated resale/scrap value range, and ranked options: repair, reuse as-is, repurpose (with DIY ideas), donate/sell, or recycle correctly.

**Report mode.** The user photographs dumped rubbish in a public place. The app attaches GPS, the server stores and moderates it, and the report appears as a pin on a map with category, size estimate and status.

### Goals

- Scan result in under 10 seconds at p90 on a normal mobile connection.
- One shared Kotlin codebase for UI and logic on both platforms; platform code only for camera, location and permissions.
- A backend one developer can run on a single VPS, with a clear path to scale out.

### Non-goals for the MVP

- Social feeds, comments, gamification or marketplace listings.
- Our own trained vision model (use a hosted multimodal model behind an interface).
- Automatic submission to councils or authorities (design for it, do not build it).
- Offline scanning (history is cached offline; scanning needs a connection).

### MVP acceptance, end to end

1. A new user opens the app, grants camera permission and scans an object with no sign-up.
2. They see a structured insight card and can save it to history.
3. They switch to Report mode, submit a report with a photo and GPS fix, and see their pin on the map within 5 seconds.
4. Other users see that pin, can mark it "still there" or "cleared", and can flag abuse.

## 2. Architecture and tech stack

A single Spring Boot service (a modular monolith) behind a reverse proxy, with MySQL for data, S3-compatible object storage for images, and a hosted vision model for analysis. Image analysis runs asynchronously on a MySQL-backed job queue, so the API stays fast and no Redis or message broker is needed for the MVP.

**Agents: versions below are targets. Check the latest stable release of each at build time and pin it in the version catalog (Kotlin) or `pom.xml`/`build.gradle` (Java).**

| Layer | Choice | Why |
| --- | --- | --- |
| App UI | Compose Multiplatform (shared UI) | One UI codebase; iOS support is stable |
| App logic | Kotlin Multiplatform, `commonMain` | Shared networking, state, validation |
| Networking | Ktor client + kotlinx.serialization | Multiplatform, works with generated or hand-written API client |
| DI | Koin | Simple, KMP-friendly |
| Navigation | Compose Navigation (multiplatform) or Decompose | Pick one in Phase 3 spike, record in an ADR |
| Local storage | SQLDelight (history cache), multiplatform-settings (tokens, prefs) | Offline history; tokens in platform secure storage via expect/actual |
| Images | Coil 3 | Multiplatform image loading |
| Camera, location, permissions | expect/actual: CameraX + FusedLocation (Android), AVFoundation + CoreLocation (iOS) | Only code that must be native |
| Map | MapLibre (maplibre-compose) with OpenFreeMap or MapTiler tiles | Avoids Google/Apple map lock-in; spike first, fallback is native map views via interop |
| Backend | Java 21, Spring Boot 3.x, Spring Web, Spring Security, Spring Data JPA | Mainstream, well documented, strong tooling for agents |
| Database | MySQL 8.4 LTS, Flyway migrations, spatial `POINT` SRID 4326 with spatial index | Geo queries for the map without a second database |
| Job queue | `jobs` table with `SELECT ... FOR UPDATE SKIP LOCKED` and a scheduled worker | No extra infrastructure; swap for a broker later |
| Image storage | S3-compatible bucket (Cloudflare R2, Backblaze B2, or MinIO on the VPS) | Keeps binaries out of MySQL and off VPS disk |
| Vision and insights | Gemini via the FastAPI proxy in `vision-api/`, structured JSON output (ADR 0004) | Key stays server-side; one scan call returns the insight |
| Moderation | Provider moderation API plus server-side face and number-plate blur for Report images | Privacy and safety before images become public |
| API contract | OpenAPI 3.1 (`openapi.yaml`), contract-first | Single source of truth for Java and Kotlin |
| Reverse proxy | Caddy (automatic HTTPS) | Minimal config on a VPS |
| Deployment | Docker Compose on the VPS, GitHub Actions CI/CD | Reproducible, easy rollback |
| Observability | Spring Actuator, Micrometer, structured JSON logs, Sentry (app and server) | Debuggable without a big stack |

### Request flow: Scan

1. App captures an image, downscales it to about 1600 px on the long edge, and compresses to JPEG.
2. `POST /v1/scans` uploads the image to the FastAPI vision proxy (`vision-api/`). The proxy strips EXIF, calls Gemini once with `GEMINI_API_KEY`, validates the insight JSON, and returns `200` with `status: complete` (ADR 0004).
3. History, save and delete stay specified for a later persisted scan store. The proxy does not keep images or scan rows.

### Request flow: Report

1. App captures a photo and reads GPS (with accuracy value).
2. `POST /v1/reports` uploads image, coordinates and optional note.
3. Server validates the location, blurs faces and plates, runs moderation, classifies the waste (type and size) with the same vision provider, and publishes the report.
4. `GET /v1/reports?bbox=...` feeds the map; pins cluster client-side at low zoom.

## 3. Monorepo layout and conventions

One Git repository holds the API contract, backend, app and infrastructure so an agent can change a contract and both sides in one pull request.

```text
recyclens/
├── AGENTS.md                 # rules for coding agents (see section 10)
├── docs/
│   ├── adr/                  # architecture decision records, one file per decision
│   └── plan.md               # this plan, kept current
├── api/
│   └── openapi.yaml          # source of truth for the HTTP contract
├── vision-api/               # FastAPI Gemini proxy (ADR 0004)
├── backend/                  # Java 21, Spring Boot
│   ├── src/main/java/app/recyclens/
│   │   ├── auth/             # device registration, JWT, refresh tokens
│   │   ├── scan/             # scan entities, controller, service
│   │   ├── report/           # dumping reports, map queries, confirmations
│   │   ├── vision/           # VisionAnalysisProvider + implementations
│   │   ├── moderation/       # image and text moderation, abuse flags
│   │   ├── media/            # storage client, EXIF strip, resize, blur
│   │   ├── jobs/             # queue table, worker, retry policy
│   │   └── common/           # errors, rate limiting, config
│   ├── src/main/resources/db/migration/   # Flyway V1__*.sql
│   └── src/test/
├── app/                      # Kotlin Multiplatform
│   ├── shared/               # commonMain, androidMain, iosMain
│   ├── androidApp/
│   └── iosApp/               # thin Xcode wrapper
├── infra/
│   ├── docker-compose.yml
│   ├── Caddyfile
│   └── scripts/              # backup, restore, deploy
└── .github/workflows/        # ci-backend, ci-app, deploy
```

### Conventions

- **Packages by feature**, not by layer, in the backend. Each feature package exposes a service interface; other packages call only that.
- **Contract first.** Change `api/openapi.yaml`, then regenerate server interfaces and the Kotlin client, then implement. CI fails if generated code is stale.
- **Migrations are append-only.** Never edit an applied Flyway file; add a new one.
- **Config via environment variables** (`RECYCLENS_*`), documented in `.env.example`. No secrets in Git.
- **Errors** use RFC 9457 problem details with a stable `code` field the app maps to strings.
- **Time** is UTC ISO-8601 in the API and `DATETIME(3)` UTC in MySQL.
- **IDs** are UUIDv7 stored as `BINARY(16)`; the API shows them as strings.
- **Formatting and static checks:** Spotless + Checkstyle (Java), ktlint + detekt (Kotlin). CI enforces them.
- **Tests:** JUnit 5 + Testcontainers (real MySQL) for the backend; `kotlin.test` + Ktor MockEngine for shared code; one end-to-end smoke test against a Compose stack.

## 4. MySQL data model

Eight tables cover the MVP. All use `utf8mb4`, InnoDB, UUIDv7 primary keys as `BINARY(16)`, and `created_at`/`updated_at` columns. Agents write these as Flyway migrations, starting with `V1__init.sql`.

| Table | Purpose | Key columns |
| --- | --- | --- |
| `users` | Anonymous or linked account | `id`, `status`, `auth_provider` (nullable), `provider_subject` (nullable), `created_at` |
| `devices` | Installs belonging to a user | `id`, `user_id`, `platform` (ios/android), `app_version`, `push_token` (nullable) |
| `refresh_tokens` | Rotating refresh tokens | `id`, `user_id`, `token_hash`, `expires_at`, `revoked_at` |
| `scans` | One object analysis | `id`, `user_id`, `status` (queued/processing/complete/failed), `image_key`, `image_phash`, `insight_json` (JSON), `schema_version`, `model_id`, `error_code`, `saved` (bool) |
| `reports` | One dumping report | `id`, `user_id`, `status`, `location` (POINT SRID 4326, NOT NULL, spatial index), `accuracy_m`, `waste_category`, `size_class`, `note`, `image_key`, `blurred_image_key`, `moderation_state`, `first_seen_at`, `last_confirmed_at` |
| `report_confirmations` | "Still there" / "cleared" votes | `id`, `report_id`, `user_id`, `kind`, `created_at`; unique on (`report_id`, `user_id`, day) |
| `abuse_flags` | User flags on reports | `id`, `report_id`, `user_id`, `reason`, `resolved_at` |
| `jobs` | Async work queue | `id`, `type` (analyze\_scan/process\_report), `payload_ref`, `state`, `attempts`, `run_after`, `locked_by`, `locked_until`, `last_error` |

### Enumerations

- `reports.status`: `pending_moderation`, `open`, `cleared`, `rejected`.
- `reports.waste_category`: `household`, `furniture`, `appliance`, `electronics`, `construction`, `garden`, `tyres`, `hazardous`, `mixed`, `unknown`.
- `reports.size_class`: `bag`, `multi_bag`, `car_boot`, `van_load`, `larger`.

### Rules

- Insights are stored as JSON with a `schema_version`, so the schema can evolve without a table migration. Read them through a typed Java record, never as raw maps.
- A report becomes `cleared` when it gets 3 "cleared" confirmations from distinct users and no "still there" in the last 48 hours, or when a moderator sets it.
- Original (unblurred) report images are never served publicly. Serve `blurred_image_key` only, and delete originals after 30 days.
- Scan images for unsaved scans are deleted after 30 days; saved ones stay until the user deletes them or the account.
- Map query: `ST_Within`-style bounding-box filter on `location`, `status = 'open'`, limited to 500 rows, ordered by `last_confirmed_at DESC`.

## 5. REST API contract

All endpoints live under `/v1`, use JSON except for image upload (`multipart/form-data`), and require `Authorization: Bearer <access token>` unless marked public. The agent's first deliverable is a complete `api/openapi.yaml` matching this table.

| Method and path | Purpose | Notes |
| --- | --- | --- |
| `POST /v1/auth/register` | Create an anonymous user and device, return tokens | Public. Body: platform, app version, device install id. Rate limit per IP |
| `POST /v1/auth/refresh` | Rotate refresh token, return new access token | Public. Reuse of a revoked token revokes the whole family |
| `POST /v1/auth/link` | Link Apple or Google identity to the account | Post-MVP stub; keep the route reserved |
| `POST /v1/scans` | Upload image, analyse object | Public. Multipart: `image` (JPEG, max 5 MB), optional `hint` text. Returns `200` + complete scan with insight |
| `GET /v1/scans/{id}` | Scan status and insight | `status`, `insight` when complete, `error` when failed |
| `GET /v1/scans` | Saved scan history | Cursor pagination |
| `PATCH /v1/scans/{id}` | Save or unsave | Body: `saved` |
| `DELETE /v1/scans/{id}` | Delete scan and image | Hard delete |
| `POST /v1/reports` | Create dumping report | Multipart: `image`, `lat`, `lng`, `accuracy_m`, `captured_at`, optional `note` |
| `GET /v1/reports` | Map query | Query: `bbox=minLng,minLat,maxLng,maxLat`, optional `status`, `category`. Max 500 results |
| `GET /v1/reports/{id}` | Report detail | Blurred image URL (short-lived signed), category, size, confirmations |
| `POST /v1/reports/{id}/confirmations` | "Still there" or "cleared" | Body: `kind`. One per user per day |
| `POST /v1/reports/{id}/flags` | Flag abuse | Body: `reason` |
| `DELETE /v1/me` | Delete account and all data | Required for store compliance and GDPR |
| `GET /v1/me/export` | Export user data | Async; returns download link |
| `GET /actuator/health` | Liveness and readiness | Public, not under `/v1` |

### Cross-cutting rules

- **Rate limits** (Bucket4j, keyed by user and IP): 20 scans per user per day for anonymous users, 5 reports per user per day, 60 map queries per minute. Return `429` with `Retry-After`.
- **Idempotency:** `POST /v1/scans` and `POST /v1/reports` accept an `Idempotency-Key` header so a retried upload does not create duplicates.
- **Image URLs** returned by the API are signed and expire after 15 minutes.
- **Versioning:** a `X-App-Version` header on every request; the server can answer `426` with a `min_version` field to force an update.
- **Error shape:** `application/problem+json` with `type`, `title`, `status`, `code` (for example `scan_image_unusable`, `report_location_inaccurate`, `rate_limited`).

## 6. Image analysis pipeline and insight schema

One hosted multimodal model does both recognition and insight generation in a single call, returning JSON that the server validates against a schema. This avoids a separate computer-vision stage for the MVP. A classic vision API (labels, OCR for brand and model text) can be added later as an extra input without changing the schema.

### Pipeline stages (worker)

1. **Prepare:** decode, auto-rotate, strip EXIF, resize to 1568 px long edge, compute a perceptual hash.
2. **Moderate:** reject images with people as the main subject, explicit content, or screenshots of text. Return `scan_image_unusable` with a helpful message.
3. **Analyze:** call `VisionAnalysisProvider.analyze(image, hint, locale)`. Temperature low; the prompt fixes the JSON schema, units (GBP by default, from user locale) and tone.
4. **Validate:** parse with Jackson into the `Insight` record, run JSON Schema validation, clamp numeric ranges. On failure retry once with the validation error appended, then mark the scan `failed`.
5. **Persist and cache:** save `insight_json`, `model_id`, `schema_version`. Skip the model call when an identical perceptual hash from the same user was analyzed in the last 24 hours.

### Insight schema (version 1)

```json
{
  "schema_version": 1,
  "object": {
    "name": "Wooden dining chair",
    "category": "furniture",
    "confidence": 0.86,
    "alternatives": ["Kitchen chair"]
  },
  "condition": {
    "grade": "repairable",
    "summary": "Loose rear leg joint, surface scratches.",
    "visible_defects": ["loose joint", "scratched seat"]
  },
  "current_purpose": "Seating at a dining table.",
  "materials": [
    { "name": "solid wood", "share_estimate": "most", "recyclable": false },
    { "name": "steel screws", "share_estimate": "minor", "recyclable": true }
  ],
  "value": {
    "currency": "GBP",
    "resale_low": 15,
    "resale_high": 40,
    "scrap_value": 0,
    "basis": "Comparable used chairs; condition-adjusted estimate.",
    "confidence": "low"
  },
  "options": [
    {
      "type": "repair",
      "title": "Re-glue the loose leg",
      "effort": "easy",
      "time_minutes": 45,
      "tools": ["wood glue", "clamps"],
      "steps": ["Clean old glue from the joint", "Apply glue and clamp for 24 hours"],
      "cost_estimate": 6
    },
    {
      "type": "repurpose",
      "title": "Plant stand",
      "effort": "easy",
      "time_minutes": 30,
      "tools": ["sandpaper"],
      "steps": ["Sand the seat", "Seal with outdoor varnish"]
    },
    { "type": "donate_or_sell", "title": "List locally", "where": ["local reuse groups", "online marketplaces"] },
    { "type": "recycle", "title": "Household waste recycling centre", "note": "Wood goes to the wood skip." }
  ],
  "safety_flags": [],
  "disclaimers": ["Value is an estimate, not a valuation."]
}
```

### Enumerations

- `condition.grade`: `like_new`, `good`, `worn`, `repairable`, `broken`, `unknown`.
- `options[].type`: `repair`, `reuse_as_is`, `repurpose`, `donate_or_sell`, `recycle`, `dispose_safely`. Return 3 to 5 options, ranked best first by environmental benefit and effort.
- `safety_flags`: `battery`, `electrical`, `asbestos_risk`, `sharp`, `chemical`, `gas_cylinder`, `medical`, `heavy`.

### Safety and quality rules for the prompt and the validator

- If any `safety_flags` are present, no `repair` or `repurpose` option may be offered that involves opening, heating or puncturing the item; the validator drops such options and keeps `dispose_safely`.
- Mains electrical items: no repair steps beyond "take to a qualified repairer".
- Never state a value as fact; always a range with a confidence label.
- Low confidence (< 0.5) shows the top two guesses and asks the user to confirm or add a hint, then re-runs with the hint.
- Recycling guidance is generic ("household recycling centre") in the MVP; local council rules are a post-MVP feature.

### Provider interface

```java
public interface VisionAnalysisProvider {
    Insight analyzeObject(ImageRef image, String userHint, Locale locale);
    WasteClassification classifyWaste(ImageRef image);
    String modelId();
}
```

Ship a real implementation and a `FakeVisionProvider` returning fixtures, so every test and the local dev stack run without an API key.

## 7. Kotlin Multiplatform app plan

About 90% of the app lives in `commonMain`. Platform code is limited to four interfaces implemented with `expect/actual` or injected via Koin: camera, location, secure storage and permissions.

### Architecture

- **Pattern:** MVI-style. Each screen has a `ViewModel` (androidx lifecycle, multiplatform) exposing one immutable `UiState` as a `StateFlow` and accepting `UiEvent`s. One-off effects (navigation, toasts) go through a `Channel`.
- **Layers:** `ui` (Compose screens) → `presentation` (view models) → `domain` (use cases, models) → `data` (repositories, Ktor API, SQLDelight).
- **Generated client:** the Ktor API client is generated from `api/openapi.yaml`. If generation proves unreliable for multipart upload, hand-write the client and add a contract test that checks it against the spec.
- **Auth:** on first launch call `/auth/register`, store tokens in Keychain (iOS) and EncryptedSharedPreferences/Keystore (Android). A Ktor `Auth` plugin refreshes tokens on `401`.

### Screens

| Screen | Mode | Contents |
| --- | --- | --- |
| Onboarding | Both | Two cards explaining Scan and Report; permission rationale for camera and location |
| Camera | Both | Full-screen preview, shutter, segmented switch Scan / Report, flash toggle, gallery pick |
| Scan progress | Scan | Captured image, animated progress, polling status, retry and cancel |
| Insight detail | Scan | Object header, condition chip, materials, value range, option cards that expand to steps, safety banner, save button |
| History | Scan | Saved scans list, search, swipe to delete |
| Report confirm | Report | Photo, address-free coordinates preview on a small map, note field, consent line, submit |
| Map | Report | Full-screen map, clustered pins coloured by status, bottom sheet detail, "Still there" / "Cleared" / "Flag" actions |
| Settings | Both | Units and currency, delete my data, export my data, privacy policy, licences |

### Platform-specific work

| Concern | Android | iOS |
| --- | --- | --- |
| Camera | CameraX preview and capture | AVFoundation via `UIKitView` interop |
| Location | FusedLocationProvider, high accuracy, single fix with timeout | CoreLocation, `requestLocation` with desired accuracy 10 m |
| Secure storage | EncryptedSharedPreferences | Keychain |
| Permissions | `ActivityResultContracts` wrapper | `AVCaptureDevice` / `CLLocationManager` wrappers |
| Image compression | Bitmap scaling to JPEG | `UIImage` scaling to JPEG, behind the same `ImageProcessor` interface |

### App rules

- Request camera permission only when the user first opens the camera; request location only when entering Report mode.
- Reject a report when GPS accuracy is worse than 50 m; ask the user to wait for a better fix.
- Never upload from the gallery in Report mode without a location the user confirms on the map.
- Every list and detail screen has loading, empty and error states, with strings in a resource file ready for localisation.
- Support light and dark themes, dynamic type, and TalkBack/VoiceOver labels on all controls.
- Minimum OS: Android 8 (API 26), iOS 16.

## 8. Security, privacy, moderation and deployment

The Report mode publishes photos taken in public places with a location, so privacy and abuse handling are launch requirements, not polish. This plan assumes the first release targets the UK, so UK GDPR applies.

### Security

- JWT access tokens (15 minutes) and rotating refresh tokens (30 days), hashed at rest. Sign with an asymmetric key; keep the private key in an environment secret, not in Git.
- Validate uploads by magic bytes, not file extension. Cap size at 5 MB and dimensions at 8000 px. Re-encode every image server-side.
- Bucket is private. The app only ever sees short-lived signed URLs.
- Parameterised queries only (JPA). Bean Validation on every request body.
- Rate limiting on every public and write endpoint (see section 5).
- Dependency and secret scanning in CI (Dependabot, `gitleaks`).
- Fail2ban and a host firewall on the VPS; only ports 22 (key-only), 80 and 443 open.

### Privacy

- Collect no names or emails in the MVP. Anonymous accounts only.
- Report images are processed to blur faces and number plates before publication. If blurring fails, the report stays in `pending_moderation`.
- Public report data is limited to a blurred photo, category, size, status and coordinates rounded to about 10 m. Do not expose user ids.
- Reports within 30 m of a residential address marker are flagged for manual review (to avoid targeting individuals). The plan only requires the flag; the data source is a post-MVP decision.
- In-app delete and export (`DELETE /v1/me`, `GET /v1/me/export`), a privacy policy page, and accurate App Store privacy labels and Google Play data-safety answers.

### Moderation and abuse

- Automated: image moderation on every upload, plus a check that Report images show waste, not people or property interiors.
- Reactive: any user can flag; 3 flags auto-hide a report pending review.
- A minimal admin endpoint set (`/admin/reports`, protected by a static admin token over an IP allowlist) lists the review queue and approves or rejects reports. A web admin UI is post-MVP.
- Location integrity: compare the photo's capture time with `captured_at` and the server receive time; reject captures older than 10 minutes in Report mode.

### Deployment

- The vision API deploys to Google Cloud Run from `.github/workflows/deploy-vision-api.yml` (ADR 0004). `GEMINI_API_KEY` stays in Secret Manager.
- One VPS (4 vCPU, 8 GB RAM, 80 GB SSD is enough to start) running Docker Compose: `caddy`, `backend`, `mysql`. Object storage stays off-box.
- GitHub Actions builds the backend image, runs tests with Testcontainers, pushes to GitHub Container Registry, then SSHes to the VPS and runs a rolling `docker compose up -d` with a health check gate.
- Nightly `mysqldump` (or Percona XtraBackup) encrypted and copied to object storage; retain 14 days. **A restore must be rehearsed and scripted (`infra/scripts/restore.sh`) before launch.**
- Staging and production share the same Compose file with different env files; staging runs on the same VPS under a separate subdomain until traffic justifies a second host.
- Mobile builds: Fastlane lanes for TestFlight and Google Play internal testing, triggered by version tags.

## 9. Phased build plan

Eight phases, each ending in a gate the agent must pass before starting the next. Within a phase, tasks are ordered; tasks marked **(parallel)** can run in separate agent sessions. Phases 1 to 2 (backend) and Phase 3 (app skeleton) can overlap once Phase 0's contract exists, using the `FakeVisionProvider` and a mock server.

### Phase 0: Foundations

- [ ] Create the monorepo with the layout in section 3, `AGENTS.md`, `.editorconfig`, `.gitignore`, `.env.example`.
- [ ] Write `api/openapi.yaml` for every endpoint in section 5, with schemas, error responses and examples.
- [ ] Write `docs/adr/0001-stack.md` recording the choices in section 2 and the reasons.
- [ ] Set up GitHub Actions: backend build and test, app build (Android debug, iOS simulator), lint jobs, OpenAPI validation.
- [ ] Add `infra/docker-compose.dev.yml` with MySQL 8.4 and MinIO for local development.

**Gate:** `docker compose up` starts the dev dependencies; CI is green on an empty skeleton; the OpenAPI file validates with no warnings.

### Phase 1: Backend core

- [ ] Spring Boot project, package layout, Actuator health, problem-details error handler, request logging with a request id.
- [ ] Flyway `V1__init.sql` for all eight tables from section 4, including the spatial index.
- [ ] Auth module: register, refresh with rotation and reuse detection, JWT filter, per-user context.
- [ ] Media module: S3 client, upload validation, EXIF strip, resize, signed URL generation.
- [ ] Rate limiting filter and idempotency-key support.
- [ ] `DELETE /v1/me` with cascading deletion of rows and stored images.

**Gate:** Testcontainers integration tests pass for auth, media and deletion; a user can register, refresh, upload an image and delete their account via `curl` against the running service.

### Phase 2: Scan pipeline

- [ ] `jobs` table worker with claim/lock, retry with exponential backoff (max 3 attempts), and a dead-letter state.
- [ ] `VisionAnalysisProvider` interface, `FakeVisionProvider` fixtures (10 varied objects), and one real provider implementation selected by config.
- [ ] Insight record, JSON Schema, validator including the safety rules from section 6.
- [ ] Scan endpoints: create (`202`), get, list, patch, delete.
- [ ] Prompt file under `backend/src/main/resources/prompts/` with a versioned name; tests assert the schema, not exact wording.
- [ ] Evaluation script: run 30 labelled sample photos through the real provider and report object accuracy, schema-validity rate, p50/p90 latency and cost per scan.

**Gate:** end-to-end scan works with the fake provider in CI; with the real provider, at least 95% of the 30-image set yields schema-valid output and p90 latency is under 10 s. Record results in `docs/eval/scan-v1.md`.

### Phase 3: App skeleton (can start after Phase 0) **(parallel with Phases 1 to 2)**

- [ ] KMP project with `shared`, `androidApp`, `iosApp`; version catalog; Compose Multiplatform; Koin; Ktor; SQLDelight.
- [ ] Spike, one day each, each ending in an ADR: map library (MapLibre vs native interop) and navigation library.
- [ ] Generated or hand-written API client with a `MockEngine`-based test suite.
- [ ] `expect/actual` implementations for camera, location, secure storage, permissions and image processing.
- [ ] Design system: theme, typography, colours, shared components (button, chip, card, banner, empty and error states).
- [ ] Onboarding and Camera screens with the mode switch.

**Gate:** the app runs on an Android emulator and an iOS simulator, takes a photo, and shows it; unit tests for the data layer pass in CI.

### Phase 4: Scan feature in the app

- [ ] Auth bootstrap (register on first launch, token storage, refresh on `401`).
- [ ] Scan flow: capture, compress, upload, poll, progress screen, failure and retry states.
- [ ] Insight detail screen rendering every field in the schema, with safety banner and disclaimers.
- [ ] History screen backed by SQLDelight, synced with `GET /v1/scans`.
- [ ] Low-confidence flow: confirm or add a hint, then re-run.

**Gate:** on a physical Android phone and a physical iPhone, scanning 10 test objects produces a rendered insight card each time against the staging backend. Screenshots committed to `docs/screens/`.

### Phase 5: Report feature and map

- [ ] Backend: report create, process job (blur, moderate, classify), map bbox query, detail, confirmations, flags, auto-clear rule.
- [ ] Face and number-plate blur implementation (start with an on-server detector; keep it behind a `Redactor` interface).
- [ ] Admin review endpoints and a documented procedure for the human moderator.
- [ ] App: Report camera flow with location fix and accuracy gate, confirm screen, map screen with clustering, detail sheet, confirm/flag actions.
- [ ] Seed script that creates 200 synthetic reports around a test area for map performance checks.

**Gate:** a report submitted on a phone appears on another phone's map within 5 s of processing; 200 seeded pins pan and zoom at 60 fps on a mid-range Android device; blurred images contain no readable plates in the 10-image test set.

### Phase 6: Hardening

- [ ] Rate-limit and abuse tests; a script that fires bursts and checks `429` behaviour.
- [ ] Account export, privacy policy and settings screen, store-compliance review against the checklists.
- [ ] Observability: Micrometer metrics (scan latency, job queue depth, failures by code), Sentry in app and server, one dashboard and three alerts (health down, queue depth above 50, error rate above 5%).
- [ ] Load test with k6: 50 concurrent users, mixed scan and map traffic; fix the top two bottlenecks.
- [ ] Backups running and a restore rehearsed end to end.

**Gate:** load test meets the p90 target in section 1; restore rehearsal documented with timings; no high or critical findings from dependency and secret scans.

### Phase 7: Beta release

- [ ] Production VPS provisioned with the Compose stack, domain, HTTPS, firewall and the deploy workflow.
- [ ] Fastlane lanes; internal test builds on TestFlight and Google Play.
- [ ] Store listings, screenshots, privacy answers (human tasks, see section 10).
- [ ] Closed beta with 20 to 50 users; collect crash and feedback data for two weeks.

**Gate:** two weeks of beta with crash-free sessions above 99% and no unresolved privacy or moderation incidents.

### After the MVP (not in scope now)

- Local council recycling rules and drop-off locations; authority reporting integration.
- Sign in with Apple and Google, plus the account link endpoint.
- Web admin dashboard; push notifications when a nearby report is cleared.
- Barcode and text recognition as extra inputs; scan-to-marketplace listing drafts.

## 10. Agent working rules, human tasks, risks and open decisions

Start by creating `AGENTS.md` in the repo root containing the rules below, then work through section 9 in order.

### Rules for coding agents

1. **Read first.** Read this plan and `docs/adr/` before changing anything. If code and plan disagree, stop and record the discrepancy in an ADR or a note to the human.
2. **Small, reviewable changes.** One task checkbox per pull request where possible. Each PR states what changed, how it was tested, and which checkbox it closes.
3. **Definition of done.** Code compiles, lint passes, new behaviour has tests, migrations apply on an empty database and on the previous schema, OpenAPI is updated if the API changed, and docs are updated.
4. **Contract first.** Never change an endpoint without updating `api/openapi.yaml` in the same PR.
5. **No secrets.** Never commit keys, tokens or real user data. Use `.env.example` for names only.
6. **No invented facts about the world.** Do not hard-code library versions from memory; check the latest stable release and pin it. Do not claim a store policy or legal requirement without citing the source in the ADR.
7. **Prefer boring.** Use the chosen stack. Adding a dependency or a new service (Redis, Kafka, a second database) needs an ADR with the reason.
8. **Run the gate.** Do not mark a phase complete until its gate criteria are demonstrated and the evidence is committed or linked.
9. **Ask on irreversible or paid actions.** Provisioning servers, buying domains, spending on a model API above the agreed budget, or publishing to stores is a human decision.

### Tasks only a human can do

- Create Apple Developer and Google Play developer accounts, and accept their agreements.
- Choose and pay for the VPS, domain, object storage and vision model API; supply keys as environment secrets.
- Write or approve the privacy policy and terms; confirm UK GDPR obligations (including ICO registration) with a professional.
- Decide the moderation process: who reviews flagged reports and within what time.
- Provide the 30 labelled sample photos for the Phase 2 evaluation and 10 report test photos for Phase 5.
- Produce the app icon, name and store listing text and screenshots.

### Risks and mitigations

| Risk | Likelihood | Impact | Mitigation |
| --- | --- | --- | --- |
| Vision model cost per scan too high | Medium | High | Measure cost in Phase 2; daily per-user cap; resize to 1568 px; hash-based cache; switch provider via the interface |
| Insight quality is inconsistent or unsafe | Medium | High | Schema validation, safety-flag rules, confidence handling, evaluation set re-run on every prompt change |
| KMP map or camera interop is rough on iOS | Medium | Medium | Time-boxed spikes in Phase 3; fallback to native views through `expect/actual` |
| Reports expose individuals or private property | Medium | High | Blur, coordinate rounding, residential-proximity review flag, flag-and-hide, 30-day original deletion |
| Fake or malicious reports | High | Medium | Rate limits, location and time checks, distinct-user confirmations, moderator tools |
| Store rejection (privacy, camera or location usage) | Medium | Medium | Permission just-in-time with clear rationale, in-app delete, accurate privacy labels |
| Single-VPS outage or data loss | Low | High | Tested backups, off-box object storage, documented rebuild from `infra/` in under an hour |

### Open decisions for the product owner

- **App name and branding** (Recyclens is a placeholder).
- **Launch region and language.** The plan assumes the UK and English; currency defaults to GBP.
- **Vision provider and monthly budget.** Determines the per-user daily scan cap.
- **Accounts.** Anonymous-only at launch (assumed), or require sign-in before Report mode to deter abuse.
- **Business model.** Free, ads, or a paid tier; affects analytics and the consent screen.
- **Public visibility of the map.** Fully public (assumed) or only for signed-in users.
- **Map tile provider** and its terms for your expected volume.
