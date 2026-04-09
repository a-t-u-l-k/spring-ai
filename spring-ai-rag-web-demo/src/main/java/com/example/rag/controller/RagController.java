package com.example.rag.controller;

import com.example.rag.model.AskRequest;
import com.example.rag.model.AskResponse;
import com.example.rag.model.DocumentInfo;
import com.example.rag.model.EvalRequest;
import com.example.rag.model.EvalResponse;
import com.example.rag.model.OllamaModelsResponse;
import com.example.rag.model.RagPropertyUpdateRequest;
import com.example.rag.model.RetrieveRequest;
import com.example.rag.model.RetrievedChunkView;
import com.example.rag.model.SqlQueryRequest;
import com.example.rag.model.SqlQueryResponse;
import com.example.rag.config.RagProperties;
import com.example.rag.service.RagPipelineService;
import com.example.rag.service.OllamaModelService;
import com.example.rag.service.SqlConsoleService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/rag")
@CrossOrigin
public class RagController {

    private final RagPipelineService ragPipelineService;
    private final SqlConsoleService sqlConsoleService;
    private final OllamaModelService ollamaModelService;

    public RagController(RagPipelineService ragPipelineService,
                         SqlConsoleService sqlConsoleService,
                         OllamaModelService ollamaModelService) {
        this.ragPipelineService = ragPipelineService;
        this.sqlConsoleService = sqlConsoleService;
        this.ollamaModelService = ollamaModelService;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of("status", "UP", "store", ragPipelineService.activeStore());
    }

    @PostMapping("/ask")
    public AskResponse ask(@RequestBody AskRequest request) {
        return ragPipelineService.ask(request);
    }

    @GetMapping("/documents")
    public List<DocumentInfo> documents() {
        return ragPipelineService.listDocuments();
    }

    @PostMapping(path = "/documents/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public DocumentInfo upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "category", required = false) String category
    ) throws IOException {
        String source = file.getOriginalFilename() == null ? "uploaded-doc" : file.getOriginalFilename();
        String content = ragPipelineService.extractUploadText(source, file.getBytes());
        return ragPipelineService.ingestDocument(source, content, title, category);
    }

    @GetMapping("/properties")
    public RagProperties properties() {
        return ragPipelineService.getProperties();
    }

    @GetMapping("/ollama/models")
    public OllamaModelsResponse ollamaModels() {
        return ollamaModelService.listModels();
    }

    @PutMapping("/properties")
    public RagProperties updateProperties(@RequestBody RagPropertyUpdateRequest request) {
        return ragPipelineService.updateProperties(request);
    }

    @PostMapping("/evaluate")
    public EvalResponse evaluate(@RequestBody EvalRequest request) {
        return ragPipelineService.evaluate(request);
    }

    @PostMapping("/retrieve")
    public List<RetrievedChunkView> retrieve(@RequestBody RetrieveRequest request) {
        return ragPipelineService.retrieve(request);
    }

    @PostMapping("/sql")
    public SqlQueryResponse sql(@RequestBody SqlQueryRequest request) {
        return sqlConsoleService.runReadOnlyQuery(request.sql(), request.limit());
    }
}
