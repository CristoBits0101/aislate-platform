"""Service entrypoint: `python -m retrieval.main` or `uvicorn retrieval.main:app`."""

import uvicorn

from retrieval.composition.app import build_app
from retrieval.composition.settings import Settings

app = build_app()


def run() -> None:
    """Run the HTTP server with uvicorn."""
    settings = Settings()
    uvicorn.run(app, host=settings.host, port=settings.port)


if __name__ == "__main__":
    run()
