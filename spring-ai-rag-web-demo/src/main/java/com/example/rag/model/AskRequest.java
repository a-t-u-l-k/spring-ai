package com.example.rag.model;

import java.util.Map;
import java.util.List;

public record AskRequest(
        String question,
        Integer topK,
        Map<String, Object> metadataFilters,
        List<String> selectedSources,
        String llmModel,
        String embeddingModel
) {
}
