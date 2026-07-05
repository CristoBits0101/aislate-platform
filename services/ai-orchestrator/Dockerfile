# --- build stage: install the package into an isolated prefix ---
FROM python:3.13-slim AS builder

WORKDIR /build
COPY pyproject.toml README.md ./
COPY src ./src
RUN pip install --no-cache-dir --prefix=/install .

# --- runtime stage: copy only the installed packages ---
FROM python:3.13-slim

RUN useradd --create-home --uid 1000 appuser
COPY --from=builder /install /usr/local
USER appuser

EXPOSE 8000
CMD ["uvicorn", "orchestrator.main:app", "--host", "0.0.0.0", "--port", "8000"]
