package com.example.rag.model;

public record Citation(String id, String source, String title, String snippet, double score) {
}
