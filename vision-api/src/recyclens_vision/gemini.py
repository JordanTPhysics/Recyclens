import base64
from pathlib import Path
from typing import Protocol

from google import genai
from google.genai import types

from recyclens_vision.config import Settings
from recyclens_vision.insight import (
    INSIGHT_JSON_SCHEMA,
    GeminiScanResult,
    Insight,
    apply_safety_rules,
    parse_gemini_result,
)
from recyclens_vision.problems import ApiProblem

PROMPT_PATH = Path(__file__).resolve().parents[2] / "prompts" / "scan-v1.txt"


class InsightAnalyzer(Protocol):
    model_id: str

    def analyze(self, jpeg: bytes, hint: str | None, locale: str, currency: str) -> Insight: ...


class GeminiInsightAnalyzer:
    def __init__(self, settings: Settings) -> None:
        self.model_id = settings.gemini_model
        self._settings = settings
        self._client = genai.Client(
            api_key=settings.gemini_api_key,
            # google-genai HttpOptions.timeout is milliseconds.
            http_options=types.HttpOptions(timeout=int(settings.gemini_timeout_seconds * 1000)),
        )
        self._prompt_template = PROMPT_PATH.read_text(encoding="utf-8")

    def analyze(self, jpeg: bytes, hint: str | None, locale: str, currency: str) -> Insight:
        prompt = self._prompt_template.format(
            hint=hint.strip() if hint and hint.strip() else "(none)",
            locale=locale,
            currency=currency,
        )
        last_error: Exception | None = None
        extra = ""
        for _attempt in range(2):
            try:
                result = self._call_model(jpeg, prompt + extra)
                return self._insight_or_unusable(result)
            except ApiProblem:
                raise
            except Exception as error:  # noqa: BLE001 - provider errors become a stable API code
                last_error = error
                extra = (
                    "\n\nThe previous reply failed validation. Return JSON that matches the schema."
                )
        raise ApiProblem(
            status=500,
            code="internal_error",
            title="Internal error",
            detail="The vision model could not produce a valid insight.",
        ) from last_error

    def _call_model(self, jpeg: bytes, prompt: str) -> GeminiScanResult:
        interaction = self._client.interactions.create(
            model=self.model_id,
            input=[
                {"type": "text", "text": prompt},
                {
                    "type": "image",
                    "data": base64.b64encode(jpeg).decode("utf-8"),
                    "mime_type": "image/jpeg",
                },
            ],
            response_format={
                "type": "text",
                "mime_type": "application/json",
                "schema": INSIGHT_JSON_SCHEMA,
            },
        )
        output = interaction.output_text
        if not output:
            raise ApiProblem(
                status=500,
                code="internal_error",
                title="Internal error",
                detail="The vision model returned an empty response.",
            )
        try:
            return parse_gemini_result(output)
        except ApiProblem:
            raise
        except Exception as error:
            raise ApiProblem(
                status=500,
                code="internal_error",
                title="Internal error",
                detail="The vision model returned invalid JSON.",
            ) from error

    def _insight_or_unusable(self, result: GeminiScanResult) -> Insight:
        if not result.usable or result.insight is None:
            raise ApiProblem(
                status=422,
                code="scan_image_unusable",
                title="Image cannot be analysed",
                detail=result.unusable_reason
                or (
                    "We couldn't see a single object clearly. "
                    "Try again with the object filling the frame."
                ),
            )
        return apply_safety_rules(result.insight)


def currency_for_locale(locale: str, default_currency: str) -> str:
    lowered = locale.lower()
    if lowered.startswith("en-gb") or lowered.endswith("-gb"):
        return "GBP"
    if lowered.startswith("en-us") or lowered.endswith("-us"):
        return "USD"
    if lowered.startswith("en-ie") or lowered.endswith("-ie"):
        return "EUR"
    return default_currency
