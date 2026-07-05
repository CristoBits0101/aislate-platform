"""End-to-end HTTP tests with the hashing embedder (no external services)."""

from fastapi.testclient import TestClient

from retrieval.composition.app import build_app
from retrieval.composition.settings import Settings

DOCS = {
    "cats": "cats are small felines that purr and chase mice around the house",
    "python": "python is a programming language used for backends scripts and data pipelines",
    "weather": "the weather today is sunny with a light breeze and clear skies",
}


def make_client() -> TestClient:
    settings = Settings(embedder="hashing", chunk_size=8, chunk_overlap=2)
    return TestClient(build_app(settings))


def ingest_all(client: TestClient, collection: str = "kb") -> None:
    for doc_id, text in DOCS.items():
        response = client.post(
            f"/api/retrieval/collections/{collection}/documents",
            json={"text": text, "documentId": doc_id},
        )
        assert response.status_code == 201
        body = response.json()
        assert body["documentId"] == doc_id
        assert body["chunkCount"] >= 1
        assert len(body["chunkIds"]) == body["chunkCount"]


def test_ingest_three_documents_and_query_finds_the_relevant_one_first():
    client = make_client()
    ingest_all(client)

    response = client.post(
        "/api/retrieval/collections/kb/query",
        json={"text": "python programming language", "k": 3},
    )

    assert response.status_code == 200
    results = response.json()["results"]
    assert results, "expected at least one hit"
    assert results[0]["documentId"] == "python"
    assert results[0]["score"] > 0
    scores = [hit["score"] for hit in results]
    assert scores == sorted(scores, reverse=True)


def test_query_with_mmr_enabled_returns_ordered_results():
    client = make_client()
    ingest_all(client)

    response = client.post(
        "/api/retrieval/collections/kb/query",
        json={"text": "cats purr felines", "k": 2, "useMmr": True, "mmrLambda": 0.7},
    )

    assert response.status_code == 200
    results = response.json()["results"]
    assert results[0]["documentId"] == "cats"


def test_query_on_unknown_collection_returns_empty_results():
    client = make_client()

    response = client.post(
        "/api/retrieval/collections/nowhere/query",
        json={"text": "anything"},
    )

    assert response.status_code == 200
    assert response.json()["results"] == []


def test_ingest_without_document_id_generates_one():
    client = make_client()

    response = client.post(
        "/api/retrieval/collections/kb/documents",
        json={"text": "some fresh document text"},
    )

    assert response.status_code == 201
    assert response.json()["documentId"]


def test_invalid_query_parameters_are_rejected():
    client = make_client()

    response = client.post(
        "/api/retrieval/collections/kb/query",
        json={"text": "hi", "k": 0},
    )
    assert response.status_code == 422

    response = client.post(
        "/api/retrieval/collections/kb/query",
        json={"text": "hi", "mmrLambda": 1.5},
    )
    assert response.status_code == 422
