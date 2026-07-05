"""Ollama LLM adapter: chat completions against a local Ollama server."""

from collections.abc import Sequence

import httpx

from orchestrator.application.ports import ChatMessage, Completion


class OllamaLLMAdapter:
    """Implements LLMProviderPort using the Ollama HTTP API (`/api/chat`).

    Select it with `ORCHESTRATOR_LLM_PROVIDER=ollama` and point
    `ORCHESTRATOR_SMALL_MODEL` / `ORCHESTRATOR_LARGE_MODEL` at models you have
    pulled locally (e.g. `llama3.2:1b` and `llama3.1:8b`).
    """

    provider_name = "ollama"

    def __init__(self, base_url: str = "http://localhost:11434", timeout: float = 60.0) -> None:
        self._client = httpx.AsyncClient(base_url=base_url, timeout=timeout)

    async def complete(self, model: str, messages: Sequence[ChatMessage]) -> Completion:
        """Run one non-streaming chat completion against Ollama."""
        response = await self._client.post(
            "/api/chat",
            json={
                "model": model,
                "messages": [
                    {"role": message.role, "content": message.content} for message in messages
                ],
                "stream": False,
            },
        )
        response.raise_for_status()
        data = response.json()
        return Completion(
            text=data["message"]["content"],
            input_tokens=int(data.get("prompt_eval_count", 0)),
            output_tokens=int(data.get("eval_count", 0)),
        )

    async def aclose(self) -> None:
        """Release the underlying HTTP connection pool (called on app shutdown)."""
        await self._client.aclose()
