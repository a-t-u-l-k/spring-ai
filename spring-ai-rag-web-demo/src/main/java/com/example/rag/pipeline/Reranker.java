package com.example.rag.pipeline;

import java.util.Comparator;
import java.util.List;

public class Reranker {

    // Lightweight hybrid rerank: semantic score placeholder + lexical bonus
    public List<ScoredChunk> rerank(String query, List<ScoredChunk> input, double alpha) {
        return input.stream()
                .map(c -> {
                    double lexical = c.text().toLowerCase().contains(query.toLowerCase()) ? 1.0 : 0.2;
                    double hybrid = alpha * c.score() + (1 - alpha) * lexical;
                    return new ScoredChunk(c.id(), c.text(), c.metadata(), hybrid);
                })
                .sorted(Comparator.comparingDouble(ScoredChunk::score).reversed())
                .toList();
    }
}
