"""LengthAwareRoutingPolicy (Strategy) behavior."""

from orchestrator.domain.routing import LengthAwareRoutingPolicy, ModelChoice, TaskType

SMALL = ModelChoice(model="mini", provider="test")
LARGE = ModelChoice(model="pro", provider="test")

policy = LengthAwareRoutingPolicy(small=SMALL, large=LARGE, short_prompt_max_words=5)


def test_short_chat_prompt_routes_to_small_model_with_large_fallback():
    route = policy.route("hello there", TaskType.CHAT)

    assert route == (SMALL, LARGE)


def test_long_prompt_routes_to_large_model_with_small_fallback():
    long_prompt = "word " * 6
    route = policy.route(long_prompt, TaskType.CHAT)

    assert route == (LARGE, SMALL)


def test_analysis_task_always_routes_to_large_model():
    route = policy.route("short", TaskType.ANALYSIS)

    assert route == (LARGE, SMALL)


def test_boundary_prompt_length_counts_as_short():
    exactly_five = "one two three four five"
    route = policy.route(exactly_five, TaskType.CHAT)

    assert route == (SMALL, LARGE)
