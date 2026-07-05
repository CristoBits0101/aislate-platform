"""Similarity scoring implemented by hand on plain lists of floats.

No numpy on purpose: the algorithms are implemented explicitly for clarity, and the
in-memory scale of v1 does not justify a native dependency.
"""

import math
from collections.abc import Sequence

from retrieval.domain.errors import DimensionMismatchError, InvalidScoringParameterError

Vector = Sequence[float]


def cosine_similarity(a: Vector, b: Vector) -> float:
    """Cosine similarity between two vectors.

    Formula:
        cos(a, b) = (a . b) / (||a|| * ||b||)

    Returns 0.0 when either vector has zero norm (no direction, no similarity).
    Complexity: O(d) time, O(1) space, for dimension d.

    Raises:
        DimensionMismatchError: if the vectors have different lengths.
    """
    if len(a) != len(b):
        raise DimensionMismatchError(f"vector dimensions differ: {len(a)} != {len(b)}")
    dot = 0.0
    norm_a_sq = 0.0
    norm_b_sq = 0.0
    for x, y in zip(a, b, strict=True):
        dot += x * y
        norm_a_sq += x * x
        norm_b_sq += y * y
    if norm_a_sq == 0.0 or norm_b_sq == 0.0:
        return 0.0
    return dot / (math.sqrt(norm_a_sq) * math.sqrt(norm_b_sq))


def mmr_rerank(
    query: Vector,
    candidates: Sequence[Vector],
    *,
    k: int,
    lambda_: float,
) -> list[int]:
    """Re-rank candidates with Maximal Marginal Relevance (Carbonell & Goldstein, 1998).

    Greedily builds the selected set S from the candidate set R. At each step it
    picks the candidate that maximizes:

        MMR(d) = lambda * sim(d, q) - (1 - lambda) * max_{s in S} sim(d, s)

    where `sim` is cosine similarity and `q` the query vector. The first term
    rewards relevance to the query; the second penalizes redundancy with what
    was already selected. `lambda = 1` is pure relevance ranking; `lambda = 0`
    is pure diversity. For the first pick S is empty and the penalty is 0.

    Complexity: O(k * n * d) time for n candidates of dimension d
    (each of the k rounds scans all remaining candidates; the max-similarity
    to S is maintained incrementally instead of recomputed).

    Args:
        query: the query vector.
        candidates: candidate vectors, all with the query's dimension.
        k: how many candidates to select (capped at len(candidates)).
        lambda_: relevance/diversity trade-off in [0, 1].

    Returns:
        Indices into `candidates`, in MMR selection order.
    """
    if not 0.0 <= lambda_ <= 1.0:
        raise InvalidScoringParameterError("MMR lambda must be within [0, 1]")
    if k < 0:
        raise InvalidScoringParameterError("k must not be negative")
    if k == 0 or not candidates:
        return []

    relevance = [cosine_similarity(query, candidate) for candidate in candidates]
    # max similarity of each remaining candidate to the selected set, updated per pick
    max_similarity_to_selected = [0.0] * len(candidates)
    remaining = list(range(len(candidates)))
    selected: list[int] = []

    while remaining and len(selected) < k:
        best = max(
            remaining,
            key=lambda i: lambda_ * relevance[i]
            - (1.0 - lambda_) * (max_similarity_to_selected[i] if selected else 0.0),
        )
        selected.append(best)
        remaining.remove(best)
        for i in remaining:
            similarity = cosine_similarity(candidates[i], candidates[best])
            max_similarity_to_selected[i] = max(max_similarity_to_selected[i], similarity)
    return selected
