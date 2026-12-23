import logging
import re
import uuid
from collections.abc import Callable
from typing import Annotated

from fastapi import FastAPI, File, Form, Header, Request, UploadFile
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse

from recyclens_vision.config import Settings, get_settings
from recyclens_vision.gemini import GeminiInsightAnalyzer, InsightAnalyzer, currency_for_locale
from recyclens_vision.idempotency import IdempotencyStore
from recyclens_vision.ids import new_scan_id, utc_now_iso
from recyclens_vision.images import prepare_jpeg
from recyclens_vision.problems import ApiProblem, problem_response
from recyclens_vision.rate_limit import DailyIpRateLimiter

logger = logging.getLogger("recyclens.vision")
APP_VERSION_PATTERN = re.compile(r"^\d+\.\d+\.\d+$")
HINT_MAX_LENGTH = 200


def create_app(
    settings: Settings | None = None,
    analyzer: InsightAnalyzer | None = None,
) -> FastAPI:
    resolved = settings or get_settings()
    app = FastAPI(title="Recyclens vision API", version="0.1.0", docs_url="/docs")
    app.state.settings = resolved
    app.state.analyzer = analyzer or GeminiInsightAnalyzer(resolved)
    app.state.rate_limiter = DailyIpRateLimiter(resolved.rate_scans_per_day)
    app.state.idempotency = IdempotencyStore()

    @app.middleware("http")
    async def attach_request_id(request: Request, call_next: Callable):
        request.state.request_id = request.headers.get("X-Request-Id") or str(uuid.uuid4())
        response = await call_next(request)
        response.headers["X-Request-Id"] = request.state.request_id
        return response

    @app.exception_handler(ApiProblem)
    async def handle_problem(request: Request, problem: ApiProblem) -> JSONResponse:
        return problem_response(problem, request)

    @app.exception_handler(RequestValidationError)
    async def handle_validation(request: Request, error: RequestValidationError) -> JSONResponse:
        errors = [
            {
                "field": ".".join(str(part) for part in item.get("loc", []) if part != "body"),
                "message": item.get("msg", "invalid"),
            }
            for item in error.errors()
        ]
        problem = ApiProblem(
            status=400,
            code="validation_failed",
            title="Request validation failed",
            errors=errors,
        )
        return problem_response(problem, request)

    @app.get("/actuator/health")
    async def health() -> dict[str, str]:
        return {"status": "UP"}

    @app.post("/v1/scans")
    async def create_scan(
        request: Request,
        image: Annotated[UploadFile, File()],
        hint: Annotated[str | None, Form()] = None,
        x_app_version: Annotated[str | None, Header(alias="X-App-Version")] = None,
        idempotency_key: Annotated[str | None, Header(alias="Idempotency-Key")] = None,
        accept_language: Annotated[str | None, Header(alias="Accept-Language")] = None,
    ) -> JSONResponse:
        settings: Settings = request.app.state.settings
        _require_app_version(x_app_version, settings.min_app_version)
        cleaned_hint = _clean_hint(hint)
        _check_idempotency_key(idempotency_key)

        raw = await image.read()
        jpeg = prepare_jpeg(raw)
        body_hash = request.app.state.idempotency.body_hash(jpeg, cleaned_hint)
        if idempotency_key:
            cached = request.app.state.idempotency.get(idempotency_key, body_hash)
            if cached is not None:
                return JSONResponse(status_code=200, content=cached)

        request.app.state.rate_limiter.check(_client_ip(request))

        locale = (accept_language or settings.default_locale).split(",")[0].strip()
        currency = currency_for_locale(locale, settings.default_currency)
        analyzer: InsightAnalyzer = request.app.state.analyzer
        try:
            insight = analyzer.analyze(jpeg, cleaned_hint, locale, currency)
        except ApiProblem:
            raise
        except Exception:
            logger.exception("Gemini analysis failed")
            raise ApiProblem(
                status=500,
                code="internal_error",
                title="Internal error",
                detail="The scan could not be analysed.",
            ) from None

        now = utc_now_iso()
        payload = {
            "id": new_scan_id(),
            "status": "complete",
            "saved": False,
            "hint": cleaned_hint,
            "created_at": now,
            "updated_at": now,
            "insight": insight.model_dump(mode="json"),
        }
        if idempotency_key:
            request.app.state.idempotency.put(idempotency_key, body_hash, payload)
        return JSONResponse(status_code=200, content=payload)

    return app


def _require_app_version(header: str | None, minimum: str) -> None:
    if header is None or not APP_VERSION_PATTERN.match(header):
        raise ApiProblem(
            status=400,
            code="validation_failed",
            title="Request validation failed",
            errors=[{"field": "X-App-Version", "message": "must be a semantic version"}],
        )
    if _version_tuple(header) < _version_tuple(minimum):
        raise ApiProblem(
            status=426,
            code="upgrade_required",
            title="Please update the app",
            min_version=minimum,
        )


def _clean_hint(hint: str | None) -> str | None:
    if hint is None:
        return None
    cleaned = hint.strip()
    if not cleaned:
        return None
    if len(cleaned) > HINT_MAX_LENGTH:
        raise ApiProblem(
            status=400,
            code="validation_failed",
            title="Request validation failed",
            errors=[{"field": "hint", "message": "must be 200 characters or fewer"}],
        )
    return cleaned


def _check_idempotency_key(key: str | None) -> None:
    if key is None:
        return
    if not 8 <= len(key) <= 128:
        raise ApiProblem(
            status=400,
            code="validation_failed",
            title="Request validation failed",
            errors=[{"field": "Idempotency-Key", "message": "must be 8 to 128 characters"}],
        )


def _client_ip(request: Request) -> str:
    forwarded = request.headers.get("X-Forwarded-For")
    if forwarded:
        return forwarded.split(",")[0].strip()
    if request.client and request.client.host:
        return request.client.host
    return "unknown"


def _version_tuple(value: str) -> tuple[int, int, int]:
    major, minor, patch = value.split(".")
    return int(major), int(minor), int(patch)
