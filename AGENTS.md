# AGENTS.md

Rules for coding agents working in this repository. The product plan lives in
[`docs/plan.md`](docs/plan.md); architecture decisions live in [`docs/adr/`](docs/adr/).
Work through the phases in plan section 9 in order.

## Rules

1. **Read first.** Read `docs/plan.md` and `docs/adr/` before changing anything. If code and plan
   disagree, stop and record the discrepancy in an ADR or a note to the human.
2. **Small, reviewable changes.** One task checkbox per pull request where possible. Each PR states
   what changed, how it was tested, and which checkbox it closes.
3. **Definition of done.** Code compiles, lint passes, new behaviour has tests, migrations apply on an
   empty database and on the previous schema, OpenAPI is updated if the API changed, and docs are
   updated.
4. **Contract first.** Never change an endpoint without updating `api/openapi.yaml` in the same PR.
5. **No secrets.** Never commit keys, tokens or real user data. Use `.env.example` for names only.
6. **No invented facts about the world.** Do not hard-code library versions from memory; check the
   latest stable release and pin it. Do not claim a store policy or legal requirement without citing
   the source in the ADR.
7. **Prefer boring.** Use the chosen stack. Adding a dependency or a new service (Redis, Kafka, a
   second database) needs an ADR with the reason.
8. **Run the gate.** Do not mark a phase complete until its gate criteria are demonstrated and the
   evidence is committed or linked.
9. **Ask on irreversible or paid actions.** Provisioning servers, buying domains, spending on a model
   API above the agreed budget, or publishing to stores is a human decision.

## Conventions (summary of plan section 3)

- Backend packages are by feature (`auth`, `scan`, `report`, `vision`, `moderation`, `media`, `jobs`,
  `common`). Each feature exposes a service interface; other packages call only that.
- Contract first: edit `api/openapi.yaml`, regenerate server interfaces and the Kotlin client, then
  implement. CI fails if generated code is stale.
- Flyway migrations are append-only. Never edit an applied migration; add a new one.
- Configuration comes from `RECYCLENS_*` environment variables, documented in `.env.example`.
- Errors are RFC 9457 problem details (`application/problem+json`) with a stable `code` field.
- Time is UTC ISO-8601 in the API and `DATETIME(3)` UTC in MySQL.
- IDs are UUIDv7, stored as `BINARY(16)`, exposed as strings.
- Formatting and static checks: Spotless + Checkstyle (Java), ktlint + detekt (Kotlin).
- Tests: JUnit 5 + Testcontainers (real MySQL) for the backend; `kotlin.test` + Ktor `MockEngine`
  for shared Kotlin code.

## Local commands

```sh
# Dev dependencies (MySQL 8.4 + SeaweedFS S3)
cp .env.example .env
docker compose -f infra/docker-compose.dev.yml --env-file .env up -d

# Lint the API contract (fails on any warning)
npx @redocly/cli@2.87.0 lint api/openapi.yaml

# Vision API (FastAPI Gemini proxy)
cd vision-api
pip install -r requirements-dev.txt
ruff check src tests
pytest
```
