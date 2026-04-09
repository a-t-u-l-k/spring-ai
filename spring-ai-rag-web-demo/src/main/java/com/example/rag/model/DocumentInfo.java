package com.example.rag.model;

import java.time.Instant;

public record DocumentInfo(
        String source,
        String title,
        String category,
        int chunks,
        Instant uploadedAt
) {
}
