from fastapi.testclient import TestClient
from tests.conftest import FakeAnalyzer, jpeg_bytes

from recyclens_vision.config import Settings
from recyclens_vision.insight import Insight, apply_safety_rules
from recyclens_vision.main import create_app
from recyclens_vision.problems import ApiProblem


def test_create_scan_returns_complete_insight(
    client: TestClient, auth_headers: dict[str, str]
) -> None:
    response = client.post(
        "/v1/scans",
        headers={**auth_headers, "Idempotency-Key": "scan-key-1", "Accept-Language": "en-GB"},
        files={"image": ("scan.jpg", jpeg_bytes(), "image/jpeg")},
        data={"hint": "dining chair"},
    )
    assert response.status_code == 200
    body = response.json()
    assert body["status"] == "complete"
    assert body["saved"] is False
    assert body["hint"] == "dining chair"
    assert body["insight"]["object"]["name"] == "Wooden dining chair"
    assert body["insight"]["schema_version"] == 1


def test_create_scan_rejects_non_jpeg(client: TestClient, auth_headers: dict[str, str]) -> None:
    response = client.post(
        "/v1/scans",
        headers=auth_headers,
        files={"image": ("scan.png", b"\x89PNG\r\n\x1a\n", "image/png")},
    )
    assert response.status_code == 415
    assert response.headers["content-type"].startswith("application/problem+json")
    assert response.json()["code"] == "image_unsupported_type"


def test_create_scan_rejects_missing_app_version(client: TestClient) -> None:
    response = client.post(
        "/v1/scans",
        files={"image": ("scan.jpg", jpeg_bytes(), "image/jpeg")},
    )
    assert response.status_code == 400
    assert response.json()["code"] == "validation_failed"


def test_create_scan_replays_idempotent_response(
    client: TestClient, analyzer: FakeAnalyzer, auth_headers: dict[str, str]
) -> None:
    headers = {**auth_headers, "Idempotency-Key": "scan-key-replay"}
    files = {"image": ("scan.jpg", jpeg_bytes(), "image/jpeg")}
    first = client.post("/v1/scans", headers=headers, files=files)
    second = client.post("/v1/scans", headers=headers, files=files)
    assert first.status_code == 200
    assert second.status_code == 200
    assert first.json()["id"] == second.json()["id"]
    assert analyzer.calls == 1


def test_create_scan_rate_limits(settings: Settings, auth_headers: dict[str, str]) -> None:
    limited = settings.model_copy(update={"rate_scans_per_day": 1})
    client = TestClient(create_app(settings=limited, analyzer=FakeAnalyzer()))
    files = {"image": ("scan.jpg", jpeg_bytes(), "image/jpeg")}
    first = client.post("/v1/scans", headers=auth_headers, files=files)
    second = client.post("/v1/scans", headers=auth_headers, files=files)
    assert first.status_code == 200
    assert second.status_code == 429
    assert second.json()["code"] == "rate_limited"
    assert "Retry-After" in second.headers


def test_unusable_image_returns_422(settings: Settings, auth_headers: dict[str, str]) -> None:
    analyzer = FakeAnalyzer(
        problem=ApiProblem(
            status=422,
            code="scan_image_unusable",
            title="Image cannot be analysed",
            detail="No clear object.",
        )
    )
    client = TestClient(create_app(settings=settings, analyzer=analyzer))
    response = client.post(
        "/v1/scans",
        headers=auth_headers,
        files={"image": ("scan.jpg", jpeg_bytes(), "image/jpeg")},
    )
    assert response.status_code == 422
    assert response.json()["code"] == "scan_image_unusable"


def test_safety_rules_drop_unsafe_repair() -> None:
    insight = Insight.model_validate(
        {
            "schema_version": 1,
            "object": {
                "name": "Power drill",
                "category": "electronics",
                "confidence": 0.9,
                "alternatives": [],
            },
            "condition": {
                "grade": "broken",
                "summary": "Cracked casing.",
                "visible_defects": ["cracked casing"],
            },
            "current_purpose": "Drilling holes.",
            "materials": [{"name": "plastic", "share_estimate": "most", "recyclable": True}],
            "value": {
                "currency": "GBP",
                "resale_low": 40,
                "resale_high": 10,
                "scrap_value": 1,
                "basis": "Used tools.",
                "confidence": "low",
            },
            "options": [
                {
                    "type": "repair",
                    "title": "Open the casing and replace the motor",
                    "steps": ["Open the housing", "Replace the motor"],
                },
                {"type": "recycle", "title": "Recycle as electrical waste"},
            ],
            "safety_flags": ["electrical"],
            "disclaimers": [],
        }
    )
    cleaned = apply_safety_rules(insight)
    assert cleaned.value.resale_low == 10
    assert cleaned.value.resale_high == 40
    assert all(option.type != "repair" for option in cleaned.options)
    assert any(option.type == "dispose_safely" for option in cleaned.options)
    assert any("estimate" in item.lower() for item in cleaned.disclaimers)
