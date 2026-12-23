from typing import Any, Literal

from pydantic import BaseModel, Field, ValidationError, field_validator

from recyclens_vision.problems import ApiProblem

ConditionGrade = Literal["like_new", "good", "worn", "repairable", "broken", "unknown"]
ShareEstimate = Literal["all", "most", "some", "minor", "unknown"]
ValueConfidence = Literal["low", "medium", "high"]
OptionType = Literal[
    "repair",
    "reuse_as_is",
    "repurpose",
    "donate_or_sell",
    "recycle",
    "dispose_safely",
]
SafetyFlag = Literal[
    "battery",
    "electrical",
    "asbestos_risk",
    "sharp",
    "chemical",
    "gas_cylinder",
    "medical",
    "heavy",
]
Effort = Literal["easy", "medium", "hard"]

UNSAFE_STEP_WORDS = ("open", "heat", "puncture", "cut open", "saw", "drill")


class InsightObject(BaseModel):
    name: str = Field(max_length=120)
    category: str = Field(max_length=60)
    confidence: float = Field(ge=0, le=1)
    alternatives: list[str] = Field(default_factory=list, max_length=3)


class InsightCondition(BaseModel):
    grade: ConditionGrade
    summary: str = Field(max_length=300)
    visible_defects: list[str] = Field(default_factory=list)


class InsightMaterial(BaseModel):
    name: str
    share_estimate: ShareEstimate
    recyclable: bool


class InsightValue(BaseModel):
    currency: str = Field(pattern=r"^[A-Z]{3}$")
    resale_low: float = Field(ge=0)
    resale_high: float = Field(ge=0)
    scrap_value: float = Field(ge=0)
    basis: str
    confidence: ValueConfidence


class InsightOption(BaseModel):
    type: OptionType
    title: str = Field(max_length=120)
    effort: Effort | None = None
    time_minutes: int | None = Field(default=None, ge=0)
    tools: list[str] = Field(default_factory=list)
    steps: list[str] = Field(default_factory=list)
    cost_estimate: float | None = Field(default=None, ge=0)
    where: list[str] = Field(default_factory=list)
    note: str | None = None


class Insight(BaseModel):
    schema_version: Literal[1] = 1
    object: InsightObject
    condition: InsightCondition
    current_purpose: str = Field(max_length=300)
    materials: list[InsightMaterial] = Field(default_factory=list, max_length=10)
    value: InsightValue
    options: list[InsightOption] = Field(min_length=1, max_length=5)
    safety_flags: list[SafetyFlag] = Field(default_factory=list)
    disclaimers: list[str] = Field(default_factory=list)

    @field_validator("safety_flags")
    @classmethod
    def unique_flags(cls, flags: list[SafetyFlag]) -> list[SafetyFlag]:
        return list(dict.fromkeys(flags))


class GeminiScanResult(BaseModel):
    usable: bool
    unusable_reason: str | None = None
    insight: Insight | None = None


INSIGHT_JSON_SCHEMA: dict[str, Any] = {
    "type": "object",
    "required": ["usable"],
    "properties": {
        "usable": {"type": "boolean"},
        "unusable_reason": {"type": ["string", "null"]},
        "insight": {
            "type": ["object", "null"],
            "required": [
                "schema_version",
                "object",
                "condition",
                "current_purpose",
                "materials",
                "value",
                "options",
                "safety_flags",
                "disclaimers",
            ],
            "properties": {
                "schema_version": {"type": "integer"},
                "object": {
                    "type": "object",
                    "required": ["name", "category", "confidence", "alternatives"],
                    "properties": {
                        "name": {"type": "string"},
                        "category": {"type": "string"},
                        "confidence": {"type": "number"},
                        "alternatives": {"type": "array", "items": {"type": "string"}},
                    },
                },
                "condition": {
                    "type": "object",
                    "required": ["grade", "summary", "visible_defects"],
                    "properties": {
                        "grade": {
                            "type": "string",
                            "enum": [
                                "like_new",
                                "good",
                                "worn",
                                "repairable",
                                "broken",
                                "unknown",
                            ],
                        },
                        "summary": {"type": "string"},
                        "visible_defects": {"type": "array", "items": {"type": "string"}},
                    },
                },
                "current_purpose": {"type": "string"},
                "materials": {
                    "type": "array",
                    "items": {
                        "type": "object",
                        "required": ["name", "share_estimate", "recyclable"],
                        "properties": {
                            "name": {"type": "string"},
                            "share_estimate": {
                                "type": "string",
                                "enum": ["all", "most", "some", "minor", "unknown"],
                            },
                            "recyclable": {"type": "boolean"},
                        },
                    },
                },
                "value": {
                    "type": "object",
                    "required": [
                        "currency",
                        "resale_low",
                        "resale_high",
                        "scrap_value",
                        "basis",
                        "confidence",
                    ],
                    "properties": {
                        "currency": {"type": "string"},
                        "resale_low": {"type": "number"},
                        "resale_high": {"type": "number"},
                        "scrap_value": {"type": "number"},
                        "basis": {"type": "string"},
                        "confidence": {"type": "string", "enum": ["low", "medium", "high"]},
                    },
                },
                "options": {
                    "type": "array",
                    "items": {
                        "type": "object",
                        "required": ["type", "title"],
                        "properties": {
                            "type": {
                                "type": "string",
                                "enum": [
                                    "repair",
                                    "reuse_as_is",
                                    "repurpose",
                                    "donate_or_sell",
                                    "recycle",
                                    "dispose_safely",
                                ],
                            },
                            "title": {"type": "string"},
                            "effort": {"type": "string", "enum": ["easy", "medium", "hard"]},
                            "time_minutes": {"type": "integer"},
                            "tools": {"type": "array", "items": {"type": "string"}},
                            "steps": {"type": "array", "items": {"type": "string"}},
                            "cost_estimate": {"type": "number"},
                            "where": {"type": "array", "items": {"type": "string"}},
                            "note": {"type": "string"},
                        },
                    },
                },
                "safety_flags": {
                    "type": "array",
                    "items": {
                        "type": "string",
                        "enum": [
                            "battery",
                            "electrical",
                            "asbestos_risk",
                            "sharp",
                            "chemical",
                            "gas_cylinder",
                            "medical",
                            "heavy",
                        ],
                    },
                },
                "disclaimers": {"type": "array", "items": {"type": "string"}},
            },
        },
    },
}


def parse_gemini_result(payload: str | dict[str, Any]) -> GeminiScanResult:
    try:
        if isinstance(payload, str):
            return GeminiScanResult.model_validate_json(payload)
        return GeminiScanResult.model_validate(payload)
    except ValidationError as error:
        raise ApiProblem(
            status=500,
            code="internal_error",
            title="Internal error",
            detail="The vision model returned an insight that failed schema validation.",
        ) from error


def apply_safety_rules(insight: Insight) -> Insight:
    flags = set(insight.safety_flags)
    kept: list[InsightOption] = []
    for option in insight.options:
        if flags and option.type in {"repair", "repurpose"} and _involves_opening(option):
            continue
        if "electrical" in flags and option.type == "repair" and not _qualified_repair_only(option):
            continue
        kept.append(option)
    if flags and not any(option.type == "dispose_safely" for option in kept):
        kept.append(
            InsightOption(
                type="dispose_safely",
                title="Take to a household waste recycling centre",
                note="Ask staff how to dispose of this item safely.",
            )
        )
    if not kept:
        kept = insight.options[:1]
    clamped_low = min(insight.value.resale_low, insight.value.resale_high)
    clamped_high = max(insight.value.resale_low, insight.value.resale_high)
    value = insight.value.model_copy(
        update={
            "resale_low": clamped_low,
            "resale_high": clamped_high,
            "scrap_value": max(insight.value.scrap_value, 0),
        }
    )
    disclaimers = list(insight.disclaimers)
    if not any("estimate" in item.lower() for item in disclaimers):
        disclaimers.append("Value is an estimate, not a valuation.")
    return insight.model_copy(
        update={
            "options": kept[:5],
            "value": value,
            "disclaimers": disclaimers,
            "schema_version": 1,
        }
    )


def _involves_opening(option: InsightOption) -> bool:
    text = " ".join([option.title, *option.steps]).lower()
    return any(word in text for word in UNSAFE_STEP_WORDS)


def _qualified_repair_only(option: InsightOption) -> bool:
    text = " ".join([option.title, *option.steps, option.note or ""]).lower()
    return "qualified" in text or "repairer" in text
