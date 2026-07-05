"""SlidingWindowChunker: sizes, overlap and edge cases."""

from itertools import pairwise

import pytest

from retrieval.domain.chunking import SlidingWindowChunker
from retrieval.domain.errors import InvalidChunkingConfigError


def words(n: int) -> str:
    return " ".join(f"w{i}" for i in range(n))


def test_chunks_have_expected_size_and_overlap():
    chunker = SlidingWindowChunker(chunk_size=4, overlap=2)

    chunks = chunker.split(words(10))

    assert chunks == [
        "w0 w1 w2 w3",
        "w2 w3 w4 w5",
        "w4 w5 w6 w7",
        "w6 w7 w8 w9",
    ]
    # consecutive chunks share exactly `overlap` words
    for previous, current in pairwise(chunks):
        assert previous.split()[-2:] == current.split()[:2]


def test_last_partial_window_is_kept():
    chunker = SlidingWindowChunker(chunk_size=4, overlap=1)

    chunks = chunker.split(words(6))

    assert chunks == ["w0 w1 w2 w3", "w3 w4 w5"]


def test_text_shorter_than_window_yields_single_chunk():
    chunker = SlidingWindowChunker(chunk_size=100, overlap=10)

    assert chunker.split("just a few words") == ["just a few words"]


def test_empty_and_blank_text_yield_no_chunks():
    chunker = SlidingWindowChunker(chunk_size=4, overlap=1)

    assert chunker.split("") == []
    assert chunker.split("   \n\t  ") == []


def test_no_overlap_produces_disjoint_chunks():
    chunker = SlidingWindowChunker(chunk_size=3, overlap=0)

    chunks = chunker.split(words(7))

    assert chunks == ["w0 w1 w2", "w3 w4 w5", "w6"]


@pytest.mark.parametrize(
    ("chunk_size", "overlap"),
    [(0, 0), (-1, 0), (4, 4), (4, 5), (4, -1)],
)
def test_invalid_configuration_is_rejected(chunk_size, overlap):
    with pytest.raises(InvalidChunkingConfigError):
        SlidingWindowChunker(chunk_size=chunk_size, overlap=overlap)
