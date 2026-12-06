# ADR 0001: Technology stack

- Status: Accepted
- Date: 2026-12-06
- Plan reference: `docs/plan.md` sections 2, 3 and 8

## Context

ReLoop is an iOS and Android app with two camera modes (Scan and Report), built and run by a very
small team. The plan asks for one shared app codebase, a backend that one developer can run on a
single VPS, and a clear path to scale out later. Agents must pin versions that were current at build
time rather than from memory (AGENTS.md rule 6).

## Decision

Adopt the stack in plan section 2, with the deviations listed below.

| Layer | Choice | Reason |
| --- | --- | --- |
| App UI | Compose Multiplatform | One UI codebase for Android and iOS. |
| App logic | Kotlin Multiplatform (`commonMain`) | Shared networking, state and validation. |
| Networking | Ktor client + kotlinx.serialization | Multiplatform; works with a generated or hand-written client. |
| DI | Koin | Simple and KMP-friendly. |
| Navigation | Decided in a Phase 3 spike (ADR to follow) | Compose Navigation vs Decompose needs a hands-on comparison. |
| Local storage | SQLDelight (history), multiplatform-settings + platform secure storage (tokens) | Offline history; tokens in Keychain/Keystore. |
| Images | Coil 3 | Multiplatform image loading. |
| Camera, location, permissions | `expect/actual`: CameraX + FusedLocation (Android), AVFoundation + CoreLocation (iOS) | The only code that must be native. |
| Map | MapLibre (maplibre-compose), decided in a Phase 3 spike (ADR to follow) | Avoids Google/Apple map lock-in; native views are the fallback. |
| Backend | Java 21, **Spring Boot 4.2**, Spring Web, Security, Data JPA | Mainstream and well documented. See deviation 1. |
| Backend build | **Gradle (Kotlin DSL)** | The plan allows Maven or Gradle. Gradle matches the app build, so one tool and one version catalog style cover the repo. |
| Database | MySQL 8.4 LTS, Flyway, `POINT SRID 4326` + spatial index | Geo queries for the map without a second database. |
| Job queue | `jobs` table with `SELECT ... FOR UPDATE SKIP LOCKED` | No extra infrastructure for the MVP. |
| Object storage | S3-compatible bucket off-box in staging/production (Cloudflare R2 or Backblaze B2); **SeaweedFS** for local dev and CI | Keeps binaries out of MySQL. See deviation 2. |
| Vision | Hosted multimodal model behind `VisionAnalysisProvider`, plus `FakeVisionProvider` | No model training; provider swappable; tests need no API key. |
| Moderation | Provider moderation API + server-side face/plate blur behind a `Redactor` interface | Privacy before images become public. |
| API contract | OpenAPI 3.1 in `api/openapi.yaml`, linted with Redocly CLI (`recommended-strict`) | Single source of truth; strict ruleset enforces "no warnings". |
| Reverse proxy | Caddy | Automatic HTTPS with minimal config. |
| Deployment | Docker Compose on one VPS, GitHub Actions CI/CD | Reproducible, easy rollback. |
| Observability | Actuator, Micrometer, JSON logs, Sentry | Debuggable without a large stack. |
| Secret scanning | gitleaks (CLI in CI) + Dependabot | Plan section 8. |

## Deviations from the plan

### 1. Spring Boot 4.2 instead of 3.x

The plan targets "Spring Boot 3.x". At build time, Spring Boot 3.x is out of open-source support: the
final 3.5 patch was 3.5.16 and OSS support ended on 30 June 2026. The current stable line is 4.2
(4.2.0, released 19 November 2026), with OSS support until 31 December 2027. Starting a new project
on an unsupported line contradicts the plan's intent ("check the latest stable release and pin it"),
so the backend targets Spring Boot 4.2. Java 21 is still supported by Spring Boot 4.x, so the Java
target is unchanged.

Sources:
- <https://spring.io/blog/2026/11/19/spring-boot-4-2-0-available-now/>
- <https://endoflife.date/spring-boot>

Consequence: Spring Boot 4 is built on Spring Framework 7 and Jakarta EE 11. Agents must use current
Spring Boot 4 documentation, not Spring Boot 3 examples. `RestTemplate`/`TestRestTemplate` are
deprecated in 4.2; use `RestClient`/`RestTestClient`.

### 2. SeaweedFS instead of MinIO for local S3

The plan lists MinIO as an option for local and on-VPS storage. MinIO stopped publishing community
binaries and container images in late 2025, the repository was archived in 2026, and the
`minio/minio` and `minio/mc` images were removed from Docker Hub in September 2026 (confirmed at
build time: the Docker Hub API returns "object not found" for `minio/minio`). A dependency whose
image cannot be pulled would break `docker compose up` for every new developer and CI run.

Local development and CI use SeaweedFS (`chrislusf/seaweedfs`, Apache-2.0), whose default container
command (`weed mini`) runs a single-node S3 endpoint on port 8333 and pre-creates a bucket from
environment variables. The backend talks to it through the standard S3 API, so swapping to R2 or B2
in staging and production only changes `RELOOP_S3_*` variables.

Sources:
- <https://github.com/seaweedfs/seaweedfs/wiki/Quick-Start-with-weed-mini>
- <https://vegardit.com/en/blog/minio-alternatives/>

## Pinned versions at decision time

Versions verified on 2026-12-06. Later bumps go through Dependabot PRs, not this ADR.

| Component | Version |
| --- | --- |
| MySQL image | `mysql:8.4.13` |
| SeaweedFS image | `chrislusf/seaweedfs:4.56` |
| Caddy image | `caddy:2.11.9` (Phase 7) |
| Spring Boot | 4.2.0 (Phase 1) |
| Gradle | 9.9.3 (Phase 1 and Phase 3) |
| Redocly CLI | 2.87.0 |
| gitleaks | 8.30.1 |
| GitHub Actions | `actions/checkout@v7`, `actions/setup-java@v6`, `actions/setup-node@v7`, `gradle/actions@v6` |

Kotlin, Compose Multiplatform, Ktor, Koin, SQLDelight and Coil versions are pinned in
`app/gradle/libs.versions.toml` when the app skeleton is created in Phase 3.

## Consequences

- One language family per side (Java backend, Kotlin app) and one build tool (Gradle) across the repo.
- No Redis, broker or second database in the MVP. Adding one needs a new ADR.
- The map and navigation choices stay open until their Phase 3 spikes.
