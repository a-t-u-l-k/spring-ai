package com.example.rag.model;

import java.util.Map;

public record EvalResponse(
        AskResponse answer,
        Map<String, Object> metrics
) {
}
