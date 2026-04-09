package com.example.rag.service;

import com.example.rag.pipeline.ScoredChunk;

import java.util.List;
import java.util.Map;

public interface RetrievalStore {
    void upsert(String id, String text, Map<String, Object> metadata);
    List<ScoredChunk> search(String query, int topK, Map<String, Object> filters);
    String storeType();
}
