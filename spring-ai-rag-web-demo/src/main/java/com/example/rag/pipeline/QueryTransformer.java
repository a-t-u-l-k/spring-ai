package com.example.rag.pipeline;

import java.util.ArrayList;
import java.util.List;

public class QueryTransformer {

    public String rewrite(String question) {
        return "User question: " + question + "\nReturn grounded answer with citations.";
    }

    public List<String> expand(String question) {
        List<String> variants = new ArrayList<>();
        variants.add(question);
        variants.add(question + " best practices");
        variants.add("Explain with examples: " + question);
        return variants;
    }
}
