# ADR 0004: FastAPI Gemini proxy for scan analysis

- Status: Accepted
- Date: 2026-12-23
- Plan reference: `docs/plan.md` sections 2, 5, 6 and 8; ADR 0001

## Context

The product owner chose Google AI Studio (Gemini) as the hosted multimodal model, with a single
call that sends an image plus metadata and returns the object insight. The Gemini API key must
stay off the mobile app.

The plan and ADR 0001 specify a Java Spring Boot modular monolith on a VPS, with analysis on a
MySQL job queue (`POST /v1/scans` returns `202`, then the app polls). That backend is not built
yet. The product owner asked to change architecture: add a FastAPI Gemini proxy, record this ADR,
and update the API contract.

Provisioning a Google Cloud project, Cloud Run service, or paid Gemini usage is a human decision
(AGENTS.md rule 9). This ADR covers the code and contract only.

## Decision

Add `vision-api/`, a FastAPI service that:

- Reads `GEMINI_API_KEY` from the environment (never from the app).
- Accepts `POST /v1/scans` as one multipart request (`image`, optional `hint`) and returns `200`
  with a completed `Scan` whose `insight` matches schema version 1.
- Calls Gemini through the official `google-genai` SDK Interactions API, with structured JSON
  output, then validates and applies the plan section 6 safety rules.
- Exposes `GET /actuator/health` for the existing app health check and Cloud Run probes.

Default model: `gemini-helium`, the current AI Studio general-purpose multimodal model
([Latest Gemini models](https://aistudio.google.com/docs/latest-model)). Override with
`GEMINI_MODEL`.

The service is packaged as a container that listens on `PORT` (Cloud Run default). Local runs
use port 8080 so the Android emulator can keep `http://10.0.2.2:8080`.

`POST /v1/scans` is public for this slice so a scan can run with no sign-up (plan section 1).
Anonymous JWT auth stays specified for the later Spring Boot routes (history, reports, account).
Until those routes exist, the proxy rate-limits scans per client IP.

Scan images are validated, auto-rotated, stripped of EXIF and resized in memory. The proxy does
not persist images or scan rows. History, save/delete, reports and the map remain out of scope
for this service.

## Deviations from the plan

1. **FastAPI on Google Cloud instead of Spring Boot on a VPS for scan analysis.** The product
   owner chose this so the Gemini key stays server-side with a small deployable unit. Spring Boot
   remains the planned home for auth, reports, storage and the map unless a later ADR replaces
   those too.
2. **Synchronous scan instead of `202` plus poll.** One Gemini call returns the insight in the
   `POST /v1/scans` response. `GET /v1/scans/{id}` stays in the contract for a future persisted
   history service.
3. **`GEMINI_API_KEY` instead of `RECYCLENS_VISION_API_KEY`.** The product owner asked for the
   Google AI Studio variable name. Other proxy settings keep the `RECYCLENS_*` prefix.

## Pinned versions at decision time

Verified on 2026-12-23.

| Component | Version | Source |
| --- | --- | --- |
| Python image | `python:3.14.11-slim` | [Docker Hub python](https://hub.docker.com/_/python/) |
| FastAPI | 0.168.4 | [PyPI fastapi](https://pypi.org/project/fastapi/) |
| uvicorn | 0.58.0 | [PyPI uvicorn](https://pypi.org/project/uvicorn/) |
| google-genai | 3.12.0 | [PyPI google-genai](https://pypi.org/project/google-genai/) |
| pydantic | 2.14.4 | [PyPI pydantic](https://pypi.org/project/pydantic/) |
| pydantic-settings | 2.16.4 | [PyPI pydantic-settings](https://pypi.org/project/pydantic-settings/) |
| python-multipart | 0.0.37 | [PyPI python-multipart](https://pypi.org/project/python-multipart/) |
| Pillow | 13.0.0 | [PyPI pillow](https://pypi.org/project/pillow/) |
| pytest | 9.2.0 | [PyPI pytest](https://pypi.org/project/pytest/) |
| httpx | 0.29.0 | [PyPI httpx](https://pypi.org/project/httpx/) |
| ruff | 0.17.8 | [PyPI ruff](https://pypi.org/project/ruff/) |
| google-github-actions/auth | v3 | [auth releases](https://github.com/google-github-actions/auth/releases) |
| google-github-actions/setup-gcloud | v3 | [setup-gcloud releases](https://github.com/google-github-actions/setup-gcloud/releases) |
| google-github-actions/deploy-cloudrun | v3 | [deploy-cloudrun releases](https://github.com/google-github-actions/deploy-cloudrun/releases) |
| docker/setup-buildx-action | v4 | [setup-buildx-action releases](https://github.com/docker/setup-buildx-action/releases) |
| docker/build-push-action | v7 | [build-push-action releases](https://github.com/docker/build-push-action/releases) |

Python 3.15.3 is also stable; 3.14.11 is the current 3.14 patch with a confirmed official slim
image and is the runtime pin for this service.

## Consequences

- The app scan upload waits for the insight instead of polling.
- CI runs ruff and pytest for `vision-api/` with a fake Gemini client; no API key is required.
- In-memory rate limits and idempotency keys are per process. Cloud Run with more than one
  instance will not share those counters until a later store is added (that would need an ADR).
- A human still creates the Google AI Studio key, runs `infra/scripts/setup-vision-cloud-run.sh`,
  and sets the GitHub repository variables. `.github/workflows/deploy-vision-api.yml` then builds
  the image and deploys Cloud Run with Workload Identity Federation. The Gemini key stays in
  Secret Manager as `GEMINI_API_KEY`.
