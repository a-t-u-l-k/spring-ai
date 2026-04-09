package com.example.rag.model;

import java.util.List;

public record EvalRequest(
        String question,
        String expectedAnswer,
        List<String> relevantSources,
        Integer topK,
        List<String> selectedSources
) {
}
