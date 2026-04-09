package com.example.rag.model;

import java.util.List;
import java.util.Map;

public record RetrieveRequest(
        String query,
        Integer topK,
        Map<String, Object> metadataFilters,
        List<String> selectedSources
) {
}
