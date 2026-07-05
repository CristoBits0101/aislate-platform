"""In-memory conversation repository: the default persistence adapter for v1.

Swapping to a real database later only means writing a new adapter for
ConversationRepositoryPort (e.g. asyncpg/SQL) and wiring it in the composition
root — no domain or application code changes.
"""

from orchestrator.domain.conversation import Conversation


class InMemoryConversationRepository:
    """Implements ConversationRepositoryPort with a plain dict.

    Suitable for development, demos and tests; state is lost on restart.
    """

    def __init__(self) -> None:
        self._conversations: dict[str, Conversation] = {}

    async def get(self, conversation_id: str) -> Conversation | None:
        """Load by id, or None."""
        return self._conversations.get(conversation_id)

    async def save(self, conversation: Conversation) -> None:
        """Insert or replace the aggregate."""
        self._conversations[conversation.id] = conversation
