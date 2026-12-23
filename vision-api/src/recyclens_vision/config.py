from functools import lru_cache

from pydantic import Field
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=".env",
        env_file_encoding="utf-8",
        extra="ignore",
        populate_by_name=True,
    )

    gemini_api_key: str = Field(alias="GEMINI_API_KEY")
    gemini_model: str = Field(default="gemini-helium", alias="GEMINI_MODEL")
    gemini_timeout_seconds: float = Field(default=20.0, alias="GEMINI_TIMEOUT_SECONDS")
    min_app_version: str = Field(default="0.1.0", alias="RECYCLENS_MIN_APP_VERSION")
    rate_scans_per_day: int = Field(default=20, alias="RECYCLENS_RATE_SCANS_PER_DAY")
    default_locale: str = Field(default="en-GB", alias="RECYCLENS_DEFAULT_LOCALE")
    default_currency: str = Field(default="GBP", alias="RECYCLENS_DEFAULT_CURRENCY")


@lru_cache
def get_settings() -> Settings:
    return Settings()
