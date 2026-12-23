from typing import Any

from fastapi import Request
from fastapi.responses import JSONResponse

PROBLEM_JSON = "application/problem+json"


class ApiProblem(Exception):
    def __init__(
        self,
        *,
        status: int,
        code: str,
        title: str,
        detail: str | None = None,
        errors: list[dict[str, str]] | None = None,
        retry_after: int | None = None,
        min_version: str | None = None,
    ) -> None:
        super().__init__(detail or title)
        self.status = status
        self.code = code
        self.title = title
        self.detail = detail
        self.errors = errors
        self.retry_after = retry_after
        self.min_version = min_version

    def body(self, request_id: str | None = None) -> dict[str, Any]:
        payload: dict[str, Any] = {
            "type": f"/problems/{self.code.replace('_', '-')}",
            "title": self.title,
            "status": self.status,
            "code": self.code,
        }
        if self.detail:
            payload["detail"] = self.detail
        if self.errors:
            payload["errors"] = self.errors
        if request_id:
            payload["request_id"] = request_id
        if self.min_version:
            payload["min_version"] = self.min_version
        return payload


def problem_response(problem: ApiProblem, request: Request) -> JSONResponse:
    request_id = getattr(request.state, "request_id", None)
    headers: dict[str, str] = {}
    if problem.retry_after is not None:
        headers["Retry-After"] = str(problem.retry_after)
    return JSONResponse(
        status_code=problem.status,
        content=problem.body(request_id),
        media_type=PROBLEM_JSON,
        headers=headers,
    )
