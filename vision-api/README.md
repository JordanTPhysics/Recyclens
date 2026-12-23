# Recyclens vision API

FastAPI proxy that keeps `GEMINI_API_KEY` on the server. The app sends a JPEG and optional hint
to `POST /v1/scans` and receives a completed scan with an insight.

See `docs/adr/0004-fastapi-gemini-proxy.md`.

## Local run

```sh
# from the repository root
cp .env.example .env
# put a Google AI Studio key in GEMINI_API_KEY

cd vision-api
python -m venv .venv
# Windows: .venv\Scripts\activate
# macOS/Linux: source .venv/bin/activate
pip install -r requirements-dev.txt
set PYTHONPATH=src
# macOS/Linux: export PYTHONPATH=src
uvicorn recyclens_vision.main:create_app --factory --host 0.0.0.0 --port 8080
```

Health check: `GET http://localhost:8080/actuator/health`

The Android emulator reaches the same process at `http://10.0.2.2:8080`.

## Tests

```sh
cd vision-api
pip install -r requirements-dev.txt
ruff check src tests
ruff format --check src tests
pytest
```

Tests use a fake analyser and do not call Gemini.

## Container

```sh
docker build -t recyclens-vision-api vision-api
docker run --rm -p 8080:8080 --env-file .env recyclens-vision-api
```

Cloud Run injects `PORT` and should receive `GEMINI_API_KEY` as a secret. Do not put the key in
the app, the image, or Git.

## Google Cloud deploy

GitHub Actions workflow: `.github/workflows/deploy-vision-api.yml`.

A human creates the Google Cloud project, billing, AI Studio key and GitHub variables. The
setup script creates the Artifact Registry repo, Secret Manager secret, service accounts and
Workload Identity pool. It is billable, so run it yourself:

```sh
export PROJECT_ID=your-gcp-project
export REGION=europe-west2
export GITHUB_REPOSITORY=owner/recyclens
export GEMINI_API_KEY=...
bash infra/scripts/setup-vision-cloud-run.sh
```

Then add the printed `GCP_*` and `CLOUD_RUN_*` values as GitHub repository variables. After
that, a push to `main` that changes `vision-api/` builds the image and deploys Cloud Run.
`workflow_dispatch` can run the same deploy by hand.

Until those variables exist, the deploy job is skipped.

## Environment

| Name | Required | Purpose |
| --- | --- | --- |
| `GEMINI_API_KEY` | yes | Google AI Studio key. Server only. |
| `GEMINI_MODEL` | no | Defaults to `gemini-helium`. |
| `GEMINI_TIMEOUT_SECONDS` | no | Defaults to `20`. |
| `RECYCLENS_MIN_APP_VERSION` | no | Defaults to `0.1.0`. |
| `RECYCLENS_RATE_SCANS_PER_DAY` | no | Per-IP daily scan cap. Defaults to `20`. |
