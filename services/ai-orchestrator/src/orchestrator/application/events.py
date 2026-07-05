"""Builders for events published by this service.

Shapes are contract-first: they must validate against
`contracts/events/envelope.schema.json` and
`contracts/events/llm.tokens-consumed.v1.schema.json`.
"""

from datetime import datetime

LLM_USAGE_TOPIC = "llm.usage"
TOKENS_CONSUMED_EVENT_TYPE = "llm.tokens-consumed.v1"


def build_tokens_consumed_envelope(
    *,
    event_id: str,
    occurred_at: datetime,
    user_id: str,
    conversation_id: str,
    model: str,
    provider: str,
    input_tokens: int,
    output_tokens: int,
) -> dict[str, object]:
    """Build the `llm.tokens-consumed.v1` event wrapped in the shared envelope."""
    return {
        "eventId": event_id,
        "eventType": TOKENS_CONSUMED_EVENT_TYPE,
        "occurredAt": occurred_at.isoformat(),
        "aggregateId": conversation_id,
        "payload": {
            "userId": user_id,
            "conversationId": conversation_id,
            "model": model,
            "provider": provider,
            "inputTokens": input_tokens,
            "outputTokens": output_tokens,
            "consumedAt": occurred_at.isoformat(),
        },
    }
