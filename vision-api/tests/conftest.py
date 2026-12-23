from io import BytesIO

import pytest
from fastapi.testclient import TestClient
from PIL import Image

from recyclens_vision.config import Settings
from recyclens_vision.insight import Insight
from recyclens_vision.main import create_app
from recyclens_vision.problems import ApiProblem


def jpeg_bytes(width: int = 32, height: int = 24) -> bytes:
    image = Image.new("RGB", (width, height), color=(12, 140, 70))
    buffer = BytesIO()
    image.save(buffer, format="JPEG")
    return buffer.getvalue()


SAMPLE_INSIGHT = Insight.model_validate(
    {
        "schema_version": 1,
        "object": {
            "name": "Wooden dining chair",
            "category": "furniture",
            "confidence": 0.86,
            "alternatives": ["Kitchen chair"],
        },
        "condition": {
            "grade": "repairable",
            "summary": "Loose rear leg joint, surface scratches.",
            "visible_defects": ["loose joint"],
        },
        "current_purpose": "Seating at a dining table.",
        "materials": [{"name": "solid wood", "share_estimate": "most", "recyclable": False}],
        "value": {
            "currency": "GBP",
            "resale_low": 15,
            "resale_high": 40,
            "scrap_value": 0,
            "basis": "Comparable used chairs.",
            "confidence": "low",
        },
        "options": [
            {
                "type": "repair",
                "title": "Re-glue the loose leg",
                "effort": "easy",
                "time_minutes": 45,
                "tools": ["wood glue"],
                "steps": ["Apply glue and clamp for 24 hours"],
                "cost_estimate": 6,
            },
            {"type": "recycle", "title": "Household waste recycling centre", "note": "Wood skip."},
            {"type": "donate_or_sell", "title": "List locally", "where": ["local reuse groups"]},
        ],
        "safety_flags": [],
        "disclaimers": ["Value is an estimate, not a valuation."],
    }
)


class FakeAnalyzer:
    model_id = "fake"

    def __init__(self, insight: Insight | None = None, problem: ApiProblem | None = None) -> None:
        self.insight = insight or SAMPLE_INSIGHT
        self.problem = problem
        self.calls = 0

    def analyze(self, jpeg: bytes, hint: str | None, locale: str, currency: str) -> Insight:
        self.calls += 1
        if self.problem is not None:
            raise self.problem
        return self.insight


@pytest.fixture
def settings() -> Settings:
    return Settings(
        GEMINI_API_KEY="test-key",
        GEMINI_MODEL="gemini-helium",
        RECYCLENS_MIN_APP_VERSION="0.1.0",
        RECYCLENS_RATE_SCANS_PER_DAY=20,
    )


@pytest.fixture
def analyzer() -> FakeAnalyzer:
    return FakeAnalyzer()


@pytest.fixture
def client(settings: Settings, analyzer: FakeAnalyzer) -> TestClient:
    return TestClient(create_app(settings=settings, analyzer=analyzer))


@pytest.fixture
def auth_headers() -> dict[str, str]:
    return {"X-App-Version": "0.1.0"}
