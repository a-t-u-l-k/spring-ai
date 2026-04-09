package com.example.rag.model;

import java.util.List;

public record OllamaModelsResponse(
        List<String> llmModels,
        List<String> embeddingModels,
        String message
) {
}
