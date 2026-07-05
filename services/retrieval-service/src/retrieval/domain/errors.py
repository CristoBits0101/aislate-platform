"""Domain errors for the retrieval service."""


class DomainError(Exception):
    """Base class for all domain rule violations."""


class InvalidChunkingConfigError(DomainError):
    """Chunking parameters break an invariant (size <= 0, overlap >= size, ...)."""


class DimensionMismatchError(DomainError):
    """Two vectors with different dimensions cannot be compared."""


class InvalidScoringParameterError(DomainError):
    """A scoring parameter is out of range (e.g. MMR lambda outside [0, 1])."""
