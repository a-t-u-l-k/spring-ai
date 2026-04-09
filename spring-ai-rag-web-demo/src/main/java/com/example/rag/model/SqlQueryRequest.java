package com.example.rag.model;

public record SqlQueryRequest(String sql, Integer limit) {
}
