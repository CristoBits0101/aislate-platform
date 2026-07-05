"""End-to-end HTTP tests with the echo LLM adapter (no external services)."""

from fastapi.testclient import TestClient

from orchestrator.composition.app import build_app
from orchestrator.composition.settings import Settings

USER = {"X-User-Id": "11111111-1111-1111-1111-111111111111"}
OTHER_USER = {"X-User-Id": "22222222-2222-2222-2222-222222222222"}


def make_client() -> TestClient:
    return TestClient(build_app(Settings(llm_provider="echo", usage_publisher="logging")))


def test_full_conversation_flow():
    client = make_client()

    created = client.post("/api/ai/conversations", json={}, headers=USER)
    assert created.status_code == 201
    conversation_id = created.json()["conversationId"]
    assert created.json()["status"] == "active"

    reply = client.post(
        f"/api/ai/conversations/{conversation_id}/messages",
        json={"content": "hello orchestrator"},
        headers=USER,
    )
    assert reply.status_code == 200
    body = reply.json()
    assert body["reply"]["author"] == "assistant"
    assert "hello orchestrator" in body["reply"]["content"]
    assert body["model"] == "echo-small"  # short chat routes to the small model
    assert body["provider"] == "echo"
    assert body["inputTokens"] > 0
    assert body["outputTokens"] > 0

    fetched = client.get(f"/api/ai/conversations/{conversation_id}", headers=USER)
    assert fetched.status_code == 200
    messages = fetched.json()["messages"]
    assert [m["author"] for m in messages] == ["user", "assistant"]
    assert fetched.json()["tokenBudget"]["consumed"] > 0


def test_analysis_task_routes_to_large_model():
    client = make_client()
    conversation_id = client.post("/api/ai/conversations", json={}, headers=USER).json()[
        "conversationId"
    ]

    reply = client.post(
        f"/api/ai/conversations/{conversation_id}/messages",
        json={"content": "analyze this dataset", "taskType": "analysis"},
        headers=USER,
    )

    assert reply.json()["model"] == "echo-large"


def test_exhausted_budget_returns_402_problem_details():
    client = make_client()
    conversation_id = client.post(
        "/api/ai/conversations", json={"tokenBudget": 5}, headers=USER
    ).json()["conversationId"]

    response = client.post(
        f"/api/ai/conversations/{conversation_id}/messages",
        json={"content": "one two three four five six seven eight nine ten"},
        headers=USER,
    )

    assert response.status_code == 402
    assert response.headers["content-type"].startswith("application/problem+json")
    problem = response.json()
    assert problem["status"] == 402
    assert problem["title"] == "Token Budget Exceeded"


def test_archived_conversation_returns_409_problem_details():
    client = make_client()
    conversation_id = client.post("/api/ai/conversations", json={}, headers=USER).json()[
        "conversationId"
    ]

    archived = client.post(f"/api/ai/conversations/{conversation_id}/archive", headers=USER)
    assert archived.status_code == 200
    assert archived.json()["status"] == "archived"

    response = client.post(
        f"/api/ai/conversations/{conversation_id}/messages",
        json={"content": "anyone there?"},
        headers=USER,
    )
    assert response.status_code == 409
    assert response.headers["content-type"].startswith("application/problem+json")

    re_archive = client.post(f"/api/ai/conversations/{conversation_id}/archive", headers=USER)
    assert re_archive.status_code == 409


def test_other_users_conversation_is_not_found():
    client = make_client()
    conversation_id = client.post("/api/ai/conversations", json={}, headers=USER).json()[
        "conversationId"
    ]

    response = client.get(f"/api/ai/conversations/{conversation_id}", headers=OTHER_USER)

    assert response.status_code == 404


def test_missing_identity_header_is_rejected():
    client = make_client()

    response = client.post("/api/ai/conversations", json={})

    assert response.status_code == 422
