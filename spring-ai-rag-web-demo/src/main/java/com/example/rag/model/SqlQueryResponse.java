package com.example.rag.model;

import java.util.List;
import java.util.Map;

public record SqlQueryResponse(
        boolean success,
        String message,
        List<String> columns,
        List<Map<String, Object>> rows
) {
}
