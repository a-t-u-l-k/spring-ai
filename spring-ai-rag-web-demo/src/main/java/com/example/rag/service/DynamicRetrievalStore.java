package com.example.rag.service;

import com.example.rag.config.RagProperties;
import com.example.rag.pipeline.ScoredChunk;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
@Primary
public class DynamicRetrievalStore implements RetrievalStore {

    private final RagProperties properties;
    private final InMemoryRetrievalStore inMemory;
    private final ObjectProvider<OracleRetrievalStore> oracleProvider;

    public DynamicRetrievalStore(RagProperties properties, InMemoryRetrievalStore inMemory, ObjectProvider<OracleRetrievalStore> oracleProvider) {
        this.properties = properties;
        this.inMemory = inMemory;
        this.oracleProvider = oracleProvider;
    }

    private RetrievalStore active() {
        if ("oracle".equalsIgnoreCase(properties.getStore())) {
            OracleRetrievalStore oracle = oracleProvider.getIfAvailable();
            if (oracle != null) {
                return oracle;
            }
        }
        return inMemory;
    }

    @Override
    public void upsert(String id, String text, Map<String, Object> metadata) {
        active().upsert(id, text, metadata);
    }

    @Override
    public List<ScoredChunk> search(String query, int topK, Map<String, Object> filters) {
        return active().search(query, topK, filters);
    }

    @Override
    public String storeType() {
        return active().storeType();
    }
}
