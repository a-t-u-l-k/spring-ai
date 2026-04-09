-- Example Oracle schema for vector-enabled RAG table
CREATE TABLE rag_chunks (
    id VARCHAR2(200) PRIMARY KEY,
    content CLOB,
    source VARCHAR2(200),
    title VARCHAR2(200),
    category VARCHAR2(100)
    -- Add VECTOR column depending on Oracle version/setup:
    -- embedding VECTOR(1536)
);

-- Example index placeholder:
-- CREATE VECTOR INDEX rag_chunks_vec_idx ON rag_chunks(embedding)
-- PARAMETERS('distance COSINE');
