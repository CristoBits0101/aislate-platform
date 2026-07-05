"""FastAPI router for the conversations API.

Identity: the caller is identified by the `X-User-Id` header. The API gateway
has already validated the JWT and injected this header, so this service trusts
it and performs no token verification (zero-trust stops at the gateway edge).
"""

from typing import Annotated

from fastapi import APIRouter, Header

from orchestrator.adapters.inbound.dto import (
    ConversationResponse,
    CreateConversationRequest,
    SendMessageRequest,
    SendMessageResponse,
)
from orchestrator.adapters.inbound.mappers import (
    to_conversation_response,
    to_send_message_response,
)
from orchestrator.application.use_cases import (
    ArchiveConversation,
    GetConversation,
    SendMessage,
    StartConversation,
)

UserId = Annotated[
    str,
    Header(
        alias="X-User-Id",
        min_length=1,
        description="Authenticated user id, injected by the gateway after JWT validation.",
    ),
]


def create_router(
    *,
    start_conversation: StartConversation,
    send_message: SendMessage,
    get_conversation: GetConversation,
    archive_conversation: ArchiveConversation,
) -> APIRouter:
    """Build the conversations router with use cases injected by the composition root."""
    router = APIRouter(prefix="/api/ai/conversations", tags=["conversations"])

    @router.post("", status_code=201, response_model=ConversationResponse)
    async def create(request: CreateConversationRequest, user_id: UserId) -> ConversationResponse:
        conversation = await start_conversation.execute(user_id, request.token_budget)
        return to_conversation_response(conversation)

    @router.post("/{conversation_id}/messages", response_model=SendMessageResponse)
    async def post_message(
        conversation_id: str, request: SendMessageRequest, user_id: UserId
    ) -> SendMessageResponse:
        result = await send_message.execute(
            conversation_id, user_id, request.content, request.task_type
        )
        return to_send_message_response(result)

    @router.get("/{conversation_id}", response_model=ConversationResponse)
    async def get(conversation_id: str, user_id: UserId) -> ConversationResponse:
        conversation = await get_conversation.execute(conversation_id, user_id)
        return to_conversation_response(conversation)

    @router.post("/{conversation_id}/archive", response_model=ConversationResponse)
    async def archive(conversation_id: str, user_id: UserId) -> ConversationResponse:
        conversation = await archive_conversation.execute(conversation_id, user_id)
        return to_conversation_response(conversation)

    return router
