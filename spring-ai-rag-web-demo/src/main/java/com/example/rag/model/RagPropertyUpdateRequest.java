package com.example.rag.model;

public record RagPropertyUpdateRequest(
        String store,
        Integer chunkSize,
        Integer chunkOverlap,
        Integer topK,
        Double rerankAlpha,
        Boolean queryExpansion,
        Boolean includeCitations,
        String llmModel,
        String embeddingModel
) {
}
