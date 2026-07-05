"""Model routing policy: a pure domain Strategy for picking an LLM per request.

The policy is deliberately free of IO and configuration frameworks so it can be
unit-tested exhaustively and swapped without touching use cases (Strategy pattern).
"""

from dataclasses import dataclass
from enum import StrEnum
from typing import Protocol


class TaskType(StrEnum):
    """Coarse task classification supplied by the caller."""

    CHAT = "chat"
    ANALYSIS = "analysis"


@dataclass(frozen=True, slots=True)
class ModelChoice:
    """A concrete model on a concrete provider."""

    model: str
    provider: str


class ModelRoutingPolicy(Protocol):
    """Strategy port: given a prompt and task type, return an ordered fallback chain."""

    def route(self, prompt: str, task_type: TaskType) -> tuple[ModelChoice, ...]:
        """Return the models to try, in order of preference (first is primary)."""
        ...


@dataclass(frozen=True, slots=True)
class LengthAwareRoutingPolicy:
    """Default strategy: cheap model for short chat, capable model otherwise.

    Rules:
        - CHAT prompts with at most `short_prompt_max_words` words -> small model,
          large model as fallback.
        - Anything else (long prompts or ANALYSIS tasks) -> large model,
          small model as fallback.

    The returned tuple is a fallback chain: callers try each choice in order
    until one provider call succeeds.
    """

    small: ModelChoice
    large: ModelChoice
    short_prompt_max_words: int = 64

    def route(self, prompt: str, task_type: TaskType) -> tuple[ModelChoice, ...]:
        """Pick the fallback chain for this prompt."""
        prompt_words = len(prompt.split())
        is_short_chat = (
            task_type is TaskType.CHAT and prompt_words <= self.short_prompt_max_words
        )
        if is_short_chat:
            return (self.small, self.large)
        return (self.large, self.small)
