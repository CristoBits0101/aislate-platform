"""Usage event publishers: a logging default and a documented Kafka stub."""

import json
import logging
from collections.abc import Mapping

logger = logging.getLogger("orchestrator.usage")


class LoggingUsagePublisher:
    """Implements UsageEventPublisherPort by logging the envelope as JSON.

    Default for development: usage events are visible in the console without
    requiring a broker.
    """

    async def publish(self, topic: str, envelope: Mapping[str, object]) -> None:
        """Log the event instead of publishing it."""
        logger.info("usage event -> topic=%s %s", topic, json.dumps(envelope))


class KafkaUsagePublisher:
    """Stub Kafka publisher for the `llm.usage` topic.

    Intentionally NOT wired by default so the service has zero broker
    dependencies in v1. To enable it:

        1. `pip install aiokafka`
        2. set `ORCHESTRATOR_USAGE_PUBLISHER=kafka` and
           `ORCHESTRATOR_KAFKA_BOOTSTRAP_SERVERS=host:9092`

    Production note: per `contracts/events/README.md`, events must go through a
    transactional outbox (write the envelope to an outbox table in the same
    transaction as the aggregate, and relay it to Kafka asynchronously). This
    direct publisher is a development convenience, not the production path.
    """

    def __init__(self, bootstrap_servers: str) -> None:
        try:
            from aiokafka import AIOKafkaProducer  # deferred: optional dependency
        except ImportError as error:  # pragma: no cover - requires optional dependency
            raise RuntimeError(
                "KafkaUsagePublisher requires the optional dependency 'aiokafka'; "
                "install it with `pip install aiokafka` or keep the default "
                "logging publisher (ORCHESTRATOR_USAGE_PUBLISHER=logging)."
            ) from error
        self._producer = AIOKafkaProducer(bootstrap_servers=bootstrap_servers)
        self._started = False

    async def publish(self, topic: str, envelope: Mapping[str, object]) -> None:
        """Publish the envelope as JSON to Kafka."""  # pragma: no cover
        if not self._started:
            await self._producer.start()
            self._started = True
        await self._producer.send_and_wait(topic, json.dumps(envelope).encode("utf-8"))
