import hashlib
import time
from threading import Lock
from typing import Any

from recyclens_vision.problems import ApiProblem

TTL_SECONDS = 24 * 60 * 60


class IdempotencyStore:
    def __init__(self) -> None:
        self._entries: dict[str, tuple[str, dict[str, Any], float]] = {}
        self._lock = Lock()

    def body_hash(self, image: bytes, hint: str | None) -> str:
        digest = hashlib.sha256()
        digest.update(image)
        digest.update(b"\0")
        digest.update((hint or "").encode("utf-8"))
        return digest.hexdigest()

    def get(self, key: str, body_hash: str) -> dict[str, Any] | None:
        now = time.time()
        with self._lock:
            self._purge(now)
            entry = self._entries.get(key)
            if entry is None:
                return None
            stored_hash, payload, _expires = entry
            if stored_hash != body_hash:
                raise ApiProblem(
                    status=409,
                    code="idempotency_key_conflict",
                    title="Idempotency key conflict",
                    detail="This Idempotency-Key was already used with a different request body.",
                )
            return payload

    def put(self, key: str, body_hash: str, payload: dict[str, Any]) -> None:
        with self._lock:
            self._entries[key] = (body_hash, payload, time.time() + TTL_SECONDS)

    def _purge(self, now: float) -> None:
        expired = [
            key for key, (_hash, _payload, expires) in self._entries.items() if expires <= now
        ]
        for key in expired:
            del self._entries[key]
