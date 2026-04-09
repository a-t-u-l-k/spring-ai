package com.example.rag.model;

import java.util.List;
import java.util.Map;

public record AskResponse(
        String answer,
        String rewrittenQuery,
        List<String> expandedQueries,
        List<Citation> citations,
        Map<String, Object> metrics
) {
}
