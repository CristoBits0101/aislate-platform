"""Service entrypoint: `python -m orchestrator.main` or `uvicorn orchestrator.main:app`."""

import uvicorn

from orchestrator.composition.app import build_app
from orchestrator.composition.settings import Settings

app = build_app()


def run() -> None:
    """Run the HTTP server with uvicorn."""
    settings = Settings()
    uvicorn.run(app, host=settings.host, port=settings.port)


if __name__ == "__main__":
    run()
