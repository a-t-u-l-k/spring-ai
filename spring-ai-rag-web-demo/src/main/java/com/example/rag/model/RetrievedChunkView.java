package com.example.rag.model;

import java.util.Map;

public record RetrievedChunkView(
        String id,
        String source,
        String title,
        String snippet,
        double score,
        Map<String, Object> metadata
) {
}
