package com.example.rag.pipeline;

import java.util.ArrayList;
import java.util.List;

public class Chunker {

    public List<String> split(String text, int chunkSize, int overlap) {
        List<String> chunks = new ArrayList<>();
        if (text == null || text.isBlank()) return chunks;
        int step = Math.max(1, chunkSize - overlap);
        int i = 0;
        while (i < text.length()) {
            int end = Math.min(text.length(), i + chunkSize);
            chunks.add(text.substring(i, end));
            i += step;
        }
        return chunks;
    }
}
