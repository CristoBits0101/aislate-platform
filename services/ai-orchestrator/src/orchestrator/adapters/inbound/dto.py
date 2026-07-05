"""HTTP DTOs: pydantic models decoupled from the domain (mapped explicitly)."""

from pydantic import BaseModel, ConfigDict, Field
from pydantic.alias_generators import to_camel

from orchestrator.domain.routing import TaskType


class CamelModel(BaseModel):
    """Base DTO: camelCase on the wire, snake_case in Python."""

    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True)


class CreateConversationRequest(CamelModel):
    """Body of POST /api/ai/conversations."""

    token_budget: int | None = Field(default=None, gt=0)


class SendMessageRequest(CamelModel):
    """Body of POST /api/ai/conversations/{id}/messages."""

    content: str = Field(min_length=1)
    task_type: TaskType = TaskType.CHAT


class TokenBudgetResponse(CamelModel):
    """Budget snapshot."""

    limit: int
    consumed: int
    remaining: int


class MessageResponse(CamelModel):
    """One message of the conversation history."""

    author: str
    content: str
    token_count: int


class ConversationResponse(CamelModel):
    """Full conversation view."""

    conversation_id: str
    user_id: str
    status: str
    token_budget: TokenBudgetResponse
    messages: list[MessageResponse]


class SendMessageResponse(CamelModel):
    """Assistant reply plus routing and token accounting."""

    conversation_id: str
    reply: MessageResponse
    model: str
    provider: str
    input_tokens: int
    output_tokens: int
