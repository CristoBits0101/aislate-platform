"""Cosine similarity and MMR re-ranking, with hand-built vectors."""

import pytest

from retrieval.domain.errors import DimensionMismatchError, InvalidScoringParameterError
from retrieval.domain.scoring import cosine_similarity, mmr_rerank


class TestCosineSimilarity:
    def test_identical_vectors_score_one(self):
        assert cosine_similarity([1.0, 2.0, 3.0], [1.0, 2.0, 3.0]) == pytest.approx(1.0)

    def test_orthogonal_vectors_score_zero(self):
        assert cosine_similarity([1.0, 0.0], [0.0, 1.0]) == pytest.approx(0.0)

    def test_opposite_vectors_score_minus_one(self):
        assert cosine_similarity([1.0, 0.0], [-1.0, 0.0]) == pytest.approx(-1.0)

    def test_scale_invariance(self):
        assert cosine_similarity([1.0, 1.0], [10.0, 10.0]) == pytest.approx(1.0)

    def test_zero_vector_scores_zero(self):
        assert cosine_similarity([0.0, 0.0], [1.0, 2.0]) == 0.0

    def test_dimension_mismatch_is_rejected(self):
        with pytest.raises(DimensionMismatchError):
            cosine_similarity([1.0], [1.0, 2.0])


class TestMmrRerank:
    QUERY = (1.0, 0.0, 0.0)
    RELEVANT = (0.9, 0.436, 0.0)
    DUPLICATE = (0.9, 0.436, 0.0)  # identical to RELEVANT: pure redundancy
    DIVERSE = (0.85, 0.0, 0.527)  # slightly less relevant, but different

    def test_mmr_penalizes_redundancy(self):
        """Plain cosine ranking picks the duplicate; MMR must pick the diverse one."""
        candidates = [self.RELEVANT, self.DUPLICATE, self.DIVERSE]

        by_cosine = sorted(
            range(3), key=lambda i: cosine_similarity(self.QUERY, candidates[i]), reverse=True
        )[:2]
        assert set(by_cosine) == {0, 1}  # cosine alone keeps the duplicate

        selected = mmr_rerank(self.QUERY, candidates, k=2, lambda_=0.7)

        assert selected[0] == 0  # most relevant first
        assert selected[1] == 2  # duplicate skipped in favor of the diverse candidate

    def test_lambda_one_is_pure_relevance_ranking(self):
        candidates = [self.DIVERSE, self.RELEVANT, self.DUPLICATE]

        selected = mmr_rerank(self.QUERY, candidates, k=3, lambda_=1.0)

        scores = [cosine_similarity(self.QUERY, candidates[i]) for i in selected]
        assert scores == sorted(scores, reverse=True)

    def test_k_larger_than_candidates_returns_all(self):
        selected = mmr_rerank(self.QUERY, [self.RELEVANT, self.DIVERSE], k=10, lambda_=0.5)

        assert sorted(selected) == [0, 1]

    def test_k_zero_or_no_candidates_returns_empty(self):
        assert mmr_rerank(self.QUERY, [self.RELEVANT], k=0, lambda_=0.5) == []
        assert mmr_rerank(self.QUERY, [], k=3, lambda_=0.5) == []

    @pytest.mark.parametrize("bad_lambda", [-0.1, 1.1])
    def test_lambda_out_of_range_is_rejected(self, bad_lambda):
        with pytest.raises(InvalidScoringParameterError):
            mmr_rerank(self.QUERY, [self.RELEVANT], k=1, lambda_=bad_lambda)
