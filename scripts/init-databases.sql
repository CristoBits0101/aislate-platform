-- One PostgreSQL instance, one database per service (database-per-service pattern).
-- Executed automatically on first container start.

CREATE DATABASE identity_db;
CREATE DATABASE billing_db;
CREATE DATABASE ai_db;
CREATE DATABASE learning_db;
CREATE DATABASE content_db;

GRANT ALL PRIVILEGES ON DATABASE identity_db TO aislate;
GRANT ALL PRIVILEGES ON DATABASE billing_db TO aislate;
GRANT ALL PRIVILEGES ON DATABASE ai_db TO aislate;
GRANT ALL PRIVILEGES ON DATABASE learning_db TO aislate;
GRANT ALL PRIVILEGES ON DATABASE content_db TO aislate;

-- pgvector lives only in ai_db (embeddings for retrieval-service).
\c ai_db
CREATE EXTENSION IF NOT EXISTS vector;
