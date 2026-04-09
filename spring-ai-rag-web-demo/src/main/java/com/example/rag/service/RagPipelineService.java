package com.example.rag.service;

import com.example.rag.config.RagProperties;
import com.example.rag.model.AskRequest;
import com.example.rag.model.AskResponse;
import com.example.rag.model.Citation;
import com.example.rag.model.DocumentInfo;
import com.example.rag.model.EvalRequest;
import com.example.rag.model.EvalResponse;
import com.example.rag.model.RagPropertyUpdateRequest;
import com.example.rag.model.RetrieveRequest;
import com.example.rag.model.RetrievedChunkView;
import com.example.rag.pipeline.Chunker;
import com.example.rag.pipeline.QueryTransformer;
import com.example.rag.pipeline.Reranker;
import com.example.rag.pipeline.ScoredChunk;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class RagPipelineService {

    private final RetrievalStore retrievalStore;
    private final RagProperties props;
    private final ChatClient chatClient;
    private final OllamaRuntimeService ollamaRuntimeService;
    private final Chunker chunker = new Chunker();
    private final QueryTransformer queryTransformer = new QueryTransformer();
    private final Reranker reranker = new Reranker();
    private final AtomicBoolean seeded = new AtomicBoolean(false);
    private final Map<String, DocumentInfo> documentRegistry = new ConcurrentHashMap<>();

    public RagPipelineService(RetrievalStore retrievalStore,
                              RagProperties props,
                              @Qualifier("openAiChatModel") ChatModel chatModel,
                              OllamaRuntimeService ollamaRuntimeService) {
        this.retrievalStore = retrievalStore;
        this.props = props;
        this.chatClient = ChatClient.create(chatModel);
        this.ollamaRuntimeService = ollamaRuntimeService;
    }

    public String activeStore() {
        return retrievalStore.storeType();
    }

    public synchronized void ingestLocalDocs() {
        if (seeded.get()) return;
        List<Path> files = List.of(
                Path.of("src/main/resources/docs/rag-basics.md"),
                Path.of("src/main/resources/docs/rag-advanced.md")
        );

        for (Path file : files) {
            try {
                String source = file.getFileName().toString();
                String title = source.replace(".md", "");
                String category = source.contains("advanced") ? "advanced" : "basics";
                ingestDocument(source, Files.readString(file), title, category);
            } catch (IOException e) {
                throw new RuntimeException("Failed to load file " + file, e);
            }
        }
        seeded.set(true);
    }

    public synchronized DocumentInfo ingestDocument(String sourceName, String content, String title, String category) {
        List<String> chunks = chunker.split(content, props.getChunkSize(), props.getChunkOverlap());
        int idx = 0;
        for (String chunk : chunks) {
            String id = sourceName + "-" + idx++ + "-" + UUID.randomUUID();
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("source", sourceName);
            metadata.put("title", title == null || title.isBlank() ? sourceName : title);
            metadata.put("category", category == null || category.isBlank() ? "uploaded" : category);
            retrievalStore.upsert(id, chunk, metadata);
        }
        DocumentInfo info = new DocumentInfo(
                sourceName,
                title == null || title.isBlank() ? sourceName : title,
                category == null || category.isBlank() ? "uploaded" : category,
                chunks.size(),
                Instant.now()
        );
        documentRegistry.put(sourceName, info);
        return info;
    }

    public String extractUploadText(String sourceName, byte[] data) {
        try {
            if (sourceName != null && sourceName.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
                try (PDDocument document = PDDocument.load(data)) {
                    return new PDFTextStripper().getText(document);
                }
            }
        } catch (Exception ignored) {
            // fallback to plain text decode
        }
        return new String(data, StandardCharsets.UTF_8);
    }

    public List<DocumentInfo> listDocuments() {
        ingestLocalDocs();
        return documentRegistry.values().stream()
                .sorted(Comparator.comparing(DocumentInfo::uploadedAt).reversed())
                .toList();
    }

    public RagProperties getProperties() {
        return props;
    }

    public RagProperties updateProperties(RagPropertyUpdateRequest req) {
        if (req.store() != null && !req.store().isBlank()) props.setStore(req.store());
        if (req.chunkSize() != null) props.setChunkSize(req.chunkSize());
        if (req.chunkOverlap() != null) props.setChunkOverlap(req.chunkOverlap());
        if (req.topK() != null) props.setTopK(req.topK());
        if (req.rerankAlpha() != null) props.setRerankAlpha(req.rerankAlpha());
        if (req.queryExpansion() != null) props.setQueryExpansion(req.queryExpansion());
        if (req.includeCitations() != null) props.setIncludeCitations(req.includeCitations());
        if (req.llmModel() != null && !req.llmModel().isBlank()) props.setLlmModel(req.llmModel());
        if (req.embeddingModel() != null && !req.embeddingModel().isBlank()) props.setEmbeddingModel(req.embeddingModel());
        return props;
    }

    public AskResponse ask(AskRequest req) {
        ingestLocalDocs();

        String rewritten = queryTransformer.rewrite(req.question());
        List<String> expanded = props.isQueryExpansion() ? queryTransformer.expand(req.question()) : List.of(req.question());
        int topK = req.topK() != null ? req.topK() : props.getTopK();

        List<ScoredChunk> all = new ArrayList<>();
        for (String q : expanded) {
            all.addAll(retrievalStore.search(q, topK, req.metadataFilters()));
        }

        // Deduplicate same chunk IDs across expanded queries and keep best score
        Map<String, ScoredChunk> bestById = new LinkedHashMap<>();
        for (ScoredChunk c : all) {
            ScoredChunk prev = bestById.get(c.id());
            if (prev == null || c.score() > prev.score()) {
                bestById.put(c.id(), c);
            }
        }
        all = new ArrayList<>(bestById.values());

        String embeddingModel = (req.embeddingModel() != null && !req.embeddingModel().isBlank()) ? req.embeddingModel() : props.getEmbeddingModel();
        List<ScoredChunk> reranked = reranker.rerank(req.question(), all, props.getRerankAlpha());
        reranked = semanticBoost(req.question(), reranked, embeddingModel);

        if (req.selectedSources() != null && !req.selectedSources().isEmpty()) {
            Set<String> selected = new HashSet<>(req.selectedSources());
            reranked = reranked.stream()
                    .filter(c -> selected.contains(String.valueOf(c.metadata().getOrDefault("source", ""))))
                    .toList();
        }

        reranked = reranked.stream().limit(topK).toList();

        String context = reranked.stream()
                .map(c -> "[" + c.id() + "] " + c.text())
                .reduce("", (a, b) -> a + "\n" + b);

        String llmModel = (req.llmModel() != null && !req.llmModel().isBlank()) ? req.llmModel() : props.getLlmModel();
        String answer;
        try {
            if (llmModel != null && !llmModel.isBlank() && !llmModel.startsWith("gpt-")) {
                answer = ollamaRuntimeService.generate(
                        llmModel,
                        "You are a grounded RAG assistant. Use only provided context. If missing, say you need more docs.",
                        "Question: " + req.question() + "\n\nRewritten Query: " + rewritten + "\n\nContext:\n" + context
                );
                if (answer == null || answer.isBlank()) {
                    throw new RuntimeException("Ollama generation failed");
                }
            } else {
                answer = chatClient.prompt()
                        .system("You are a grounded RAG assistant. Use only provided context. If missing, say you need more docs.")
                        .user("Question: " + req.question() + "\n\nRewritten Query: " + rewritten + "\n\nContext:\n" + context)
                        .call()
                        .content();
            }
        } catch (Exception ex) {
            String fallback = reranked.stream()
                    .limit(3)
                    .map(c -> {
                        String source = String.valueOf(c.metadata().getOrDefault("source", "unknown"));
                        String t = c.text().replaceAll("\\s+", " ").trim();
                        String snippet = t.substring(0, Math.min(t.length(), 220));
                        return "- [" + source + "] " + snippet;
                    })
                    .reduce("", (a, b) -> a + "\n" + b);
            answer = "LLM generation is unavailable (API auth/config issue). " +
                    "Retrieved evidence snippets:\n" + fallback +
                    "\n\nTip: set OPENAI_API_KEY (or ~/.codex/auth.json) to enable full generated answers.";
        }

        // Deduplicate citations for cleaner output
        Map<String, ScoredChunk> citationUnique = new LinkedHashMap<>();
        for (ScoredChunk c : reranked) {
            citationUnique.putIfAbsent(c.id(), c);
        }

        List<Citation> citations = citationUnique.values().stream()
                .map(c -> new Citation(
                        c.id(),
                        String.valueOf(c.metadata().getOrDefault("source", "unknown")),
                        String.valueOf(c.metadata().getOrDefault("title", "untitled")),
                        c.text().substring(0, Math.min(c.text().length(), 180)),
                        c.score()))
                .toList();

        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("timestamp", Instant.now().toString());
        metrics.put("retrievedCount", all.size());
        metrics.put("finalContextCount", reranked.size());
        metrics.put("store", retrievalStore.storeType());
        metrics.put("llmModel", llmModel);
        metrics.put("embeddingModel", embeddingModel);
        metrics.put("faithfulnessHint", "Check if answer statements are backed by citation snippets");

        return new AskResponse(answer, rewritten, expanded, citations, metrics);
    }

    public EvalResponse evaluate(EvalRequest request) {
        AskResponse answer = ask(new AskRequest(
                request.question(),
                request.topK(),
                Map.of(),
                request.selectedSources(),
                props.getLlmModel(),
                props.getEmbeddingModel()
        ));

        List<String> relevant = request.relevantSources() == null ? List.of() : request.relevantSources();
        Set<String> relevantSet = new HashSet<>(relevant);
        List<String> retrievedSources = answer.citations().stream().map(Citation::source).toList();
        int hitCount = (int) retrievedSources.stream().filter(relevantSet::contains).count();

        double precisionAtK = retrievedSources.isEmpty() ? 0.0 : (double) hitCount / retrievedSources.size();
        double recallAtK = relevantSet.isEmpty() ? 0.0 : (double) hitCount / relevantSet.size();

        double mrr = 0.0;
        for (int i = 0; i < retrievedSources.size(); i++) {
            if (relevantSet.contains(retrievedSources.get(i))) {
                mrr = 1.0 / (i + 1);
                break;
            }
        }

        String expected = request.expectedAnswer() == null ? "" : request.expectedAnswer();
        double faithfulnessProxy = lexicalOverlap(answer.answer(), expected);

        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("precisionAtK", round(precisionAtK));
        metrics.put("recallAtK", round(recallAtK));
        metrics.put("mrr", round(mrr));
        metrics.put("faithfulnessProxy", round(faithfulnessProxy));
        metrics.put("retrievedSources", retrievedSources);
        metrics.put("relevantSources", relevant);

        return new EvalResponse(answer, metrics);
    }

    public List<RetrievedChunkView> retrieve(RetrieveRequest request) {
        ingestLocalDocs();
        int topK = request.topK() != null ? request.topK() : props.getTopK();
        List<ScoredChunk> chunks = retrievalStore.search(request.query(), topK, request.metadataFilters());

        if (request.selectedSources() != null && !request.selectedSources().isEmpty()) {
            Set<String> selected = new HashSet<>(request.selectedSources());
            chunks = chunks.stream()
                    .filter(c -> selected.contains(String.valueOf(c.metadata().getOrDefault("source", ""))))
                    .toList();
        }

        return chunks.stream()
                .limit(topK)
                .map(c -> new RetrievedChunkView(
                        c.id(),
                        String.valueOf(c.metadata().getOrDefault("source", "unknown")),
                        String.valueOf(c.metadata().getOrDefault("title", "untitled")),
                        c.text().substring(0, Math.min(c.text().length(), 240)),
                        c.score(),
                        c.metadata()
                ))
                .toList();
    }

    private double lexicalOverlap(String a, String b) {
        if (a == null || b == null || a.isBlank() || b.isBlank()) return 0.0;
        Set<String> aa = toTerms(a);
        Set<String> bb = toTerms(b);
        if (aa.isEmpty() || bb.isEmpty()) return 0.0;
        Set<String> inter = new HashSet<>(aa);
        inter.retainAll(bb);
        return (2.0 * inter.size()) / (aa.size() + bb.size());
    }

    private Set<String> toTerms(String s) {
        Set<String> out = new HashSet<>();
        for (String t : s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]", " ").split("\\s+")) {
            if (t.length() >= 3) out.add(t);
        }
        return out;
    }

    private double round(double v) {
        return Math.round(v * 10000.0) / 10000.0;
    }

    private List<ScoredChunk> semanticBoost(String query, List<ScoredChunk> chunks, String embeddingModel) {
        if (chunks.isEmpty() || embeddingModel == null || embeddingModel.isBlank()) return chunks;
        List<Double> qv = ollamaRuntimeService.embed(embeddingModel, query);
        if (qv.isEmpty()) return chunks;
        List<ScoredChunk> out = new ArrayList<>();
        for (ScoredChunk c : chunks) {
            List<Double> cv = ollamaRuntimeService.embed(embeddingModel, c.text().substring(0, Math.min(500, c.text().length())));
            double sim = cosine(qv, cv);
            out.add(new ScoredChunk(c.id(), c.text(), c.metadata(), c.score() + (0.35 * sim)));
        }
        out.sort(Comparator.comparingDouble(ScoredChunk::score).reversed());
        return out;
    }

    private double cosine(List<Double> a, List<Double> b) {
        if (a == null || b == null || a.isEmpty() || b.isEmpty()) return 0.0;
        int n = Math.min(a.size(), b.size());
        double dot = 0.0, na = 0.0, nb = 0.0;
        for (int i = 0; i < n; i++) {
            double x = a.get(i), y = b.get(i);
            dot += x * y;
            na += x * x;
            nb += y * y;
        }
        if (na == 0 || nb == 0) return 0.0;
        return dot / (Math.sqrt(na) * Math.sqrt(nb));
    }
}
