FROM python:3.14.11-slim

ENV PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1 \
    PYTHONPATH=/app/src \
    PORT=8080

WORKDIR /app

COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY prompts ./prompts
COPY src ./src

EXPOSE 8080

# Cloud Run injects PORT. Local Compose and `docker run` keep 8080.
CMD ["sh", "-c", "uvicorn recyclens_vision.main:create_app --factory --host 0.0.0.0 --port ${PORT}"]
