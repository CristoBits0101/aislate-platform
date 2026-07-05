"""Deterministic echo LLM: the default adapter for development and tests."""

from collections.abc import Sequence

from orchestrator.application.ports import ChatMessage, Completion


class EchoLLMAdapter:
    """Implements LLMProviderPort without any external dependency.

    Behavior is a pure function of the input, which makes end-to-end tests
    fully deterministic:
        - reply text echoes the last user message, prefixed with the model name
        - input_tokens = total whitespace-separated words across all messages
        - output_tokens = words in the generated reply
    """

    provider_name = "echo"

    async def complete(self, model: str, messages: Sequence[ChatMessage]) -> Completion:
        """Produce a deterministic completion."""
        last_user_content = next(
            (message.content for message in reversed(messages) if message.role == "user"),
            "",
        )
        text = f"[{model}] You said: {last_user_content}"
        return Completion(
            text=text,
            input_tokens=sum(len(message.content.split()) for message in messages),
            output_tokens=len(text.split()),
        )
