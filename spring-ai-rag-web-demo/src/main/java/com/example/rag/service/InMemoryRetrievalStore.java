package com.example.rag.service;

import com.example.rag.pipeline.ScoredChunk;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class InMemoryRetrievalStore implements RetrievalStore {

    private final Map<String, ScoredChunk> data = new ConcurrentHashMap<>();

    @Override
    public void upsert(String id, String text, Map<String, Object> metadata) {
        data.put(id, new ScoredChunk(id, text, metadata, 0.0));
    }

    @Override
    public List<ScoredChunk> search(String query, int topK, Map<String, Object> filters) {
        String q = query.toLowerCase(Locale.ROOT);
        return data.values().stream()
                .filter(item -> matchesFilters(item.metadata(), filters))
                .map(item -> new ScoredChunk(item.id(), item.text(), item.metadata(), keywordScore(q, item.text())))
                .sorted(Comparator.comparingDouble(ScoredChunk::score).reversed())
                .limit(topK)
                .toList();
    }

    private boolean matchesFilters(Map<String, Object> md, Map<String, Object> filters) {
        if (filters == null || filters.isEmpty()) return true;
        for (var e : filters.entrySet()) {
            Object actual = md.get(e.getKey());
            if (actual == null || !actual.toString().equalsIgnoreCase(String.valueOf(e.getValue()))) {
                return false;
            }
        }
        return true;
    }

    private double keywordScore(String query, String text) {
        String t = text.toLowerCase(Locale.ROOT);
        String[] terms = query.split("\\s+");
        double score = 0.0;
        for (String term : terms) {
            if (term.length() < 3) continue;
            if (t.contains(term)) score += 1.0;
        }
        return score;
    }

    @Override
    public String storeType() {
        return "in-memory";
    }

    public List<Map<String, Object>> snapshotRows() {
        return data.values().stream().map(c -> {
            Map<String, Object> row = new HashMap<>();
            row.put("id", c.id());
            row.put("content", c.text());
            row.put("source", String.valueOf(c.metadata().getOrDefault("source", "unknown")));
            row.put("title", String.valueOf(c.metadata().getOrDefault("title", "untitled")));
            row.put("category", String.valueOf(c.metadata().getOrDefault("category", "general")));
            return row;
        }).toList();
    }
}
