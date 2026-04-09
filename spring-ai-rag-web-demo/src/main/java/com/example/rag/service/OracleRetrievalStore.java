package com.example.rag.service;

import com.example.rag.pipeline.ScoredChunk;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.Map;

@Component
@ConditionalOnProperty(name = "app.rag.store", havingValue = "oracle")
public class OracleRetrievalStore implements RetrievalStore {

    private final JdbcTemplate jdbcTemplate;

    public OracleRetrievalStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void upsert(String id, String text, Map<String, Object> metadata) {
        // Demo SQL; adapt to your Oracle Vector schema and embedding function.
        jdbcTemplate.update(
                """
                MERGE INTO rag_chunks c
                USING (SELECT ? id, ? content, ? source, ? title, ? category FROM dual) v
                ON (c.id = v.id)
                WHEN MATCHED THEN UPDATE SET c.content = v.content, c.source = v.source, c.title = v.title, c.category = v.category
                WHEN NOT MATCHED THEN INSERT (id, content, source, title, category)
                VALUES (v.id, v.content, v.source, v.title, v.category)
                """,
                id,
                text,
                String.valueOf(metadata.getOrDefault("source", "unknown")),
                String.valueOf(metadata.getOrDefault("title", "untitled")),
                String.valueOf(metadata.getOrDefault("category", "general"))
        );
    }

    @Override
    public List<ScoredChunk> search(String query, int topK, Map<String, Object> filters) {
        // Placeholder implementation for portability in this starter.
        // Replace with VECTOR_DISTANCE / COSINE similarity query against Oracle Vector indexes.
        return Collections.emptyList();
    }

    @Override
    public String storeType() {
        return "oracle";
    }
}
