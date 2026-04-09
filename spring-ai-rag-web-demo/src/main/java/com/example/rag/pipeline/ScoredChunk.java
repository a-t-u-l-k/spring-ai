package com.example.rag.pipeline;

import java.util.Map;

public record ScoredChunk(String id, String text, Map<String, Object> metadata, double score) {
}
