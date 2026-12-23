import time
from collections import defaultdict
from threading import Lock

from recyclens_vision.problems import ApiProblem

DAY_SECONDS = 24 * 60 * 60


class DailyIpRateLimiter:
    def __init__(self, limit: int) -> None:
        self.limit = limit
        self._hits: dict[str, list[float]] = defaultdict(list)
        self._lock = Lock()

    def check(self, client_ip: str) -> None:
        now = time.time()
        window_start = now - DAY_SECONDS
        with self._lock:
            hits = [stamp for stamp in self._hits[client_ip] if stamp > window_start]
            if len(hits) >= self.limit:
                retry_after = max(1, int(hits[0] + DAY_SECONDS - now) + 1)
                raise ApiProblem(
                    status=429,
                    code="rate_limited",
                    title="Too many requests",
                    detail="Daily scan limit reached. Try again later.",
                    retry_after=retry_after,
                )
            hits.append(now)
            self._hits[client_ip] = hits
