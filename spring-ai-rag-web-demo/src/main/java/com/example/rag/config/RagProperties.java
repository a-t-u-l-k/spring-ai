package com.example.rag.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.rag")
public class RagProperties {

    /** in-memory | oracle */
    private String store = "in-memory";
    private int chunkSize = 900;
    private int chunkOverlap = 120;
    private int topK = 8;
    private double rerankAlpha = 0.7;
    private boolean queryExpansion = true;
    private boolean includeCitations = true;
    private String llmModel = "gpt-4o-mini";
    private String embeddingModel = "nomic-embed-text";

    public String getStore() { return store; }
    public void setStore(String store) { this.store = store; }
    public int getChunkSize() { return chunkSize; }
    public void setChunkSize(int chunkSize) { this.chunkSize = chunkSize; }
    public int getChunkOverlap() { return chunkOverlap; }
    public void setChunkOverlap(int chunkOverlap) { this.chunkOverlap = chunkOverlap; }
    public int getTopK() { return topK; }
    public void setTopK(int topK) { this.topK = topK; }
    public double getRerankAlpha() { return rerankAlpha; }
    public void setRerankAlpha(double rerankAlpha) { this.rerankAlpha = rerankAlpha; }
    public boolean isQueryExpansion() { return queryExpansion; }
    public void setQueryExpansion(boolean queryExpansion) { this.queryExpansion = queryExpansion; }
    public boolean isIncludeCitations() { return includeCitations; }
    public void setIncludeCitations(boolean includeCitations) { this.includeCitations = includeCitations; }
    public String getLlmModel() { return llmModel; }
    public void setLlmModel(String llmModel) { this.llmModel = llmModel; }
    public String getEmbeddingModel() { return embeddingModel; }
    public void setEmbeddingModel(String embeddingModel) { this.embeddingModel = embeddingModel; }
}
