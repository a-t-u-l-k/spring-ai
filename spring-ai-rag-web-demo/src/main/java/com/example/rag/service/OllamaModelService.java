package com.example.rag.service;

import com.example.rag.model.OllamaModelsResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class OllamaModelService {

    public OllamaModelsResponse listModels() {
        try {
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
            HttpRequest req = HttpRequest.newBuilder(URI.create("http://localhost:11434/api/tags"))
                    .timeout(Duration.ofSeconds(3))
                    .GET()
                    .build();
            HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() >= 300) {
                return new OllamaModelsResponse(List.of(), List.of(), "Ollama not reachable on localhost:11434");
            }

            ObjectMapper mapper = new ObjectMapper();
            JsonNode root = mapper.readTree(res.body());
            JsonNode models = root.path("models");
            List<String> llm = new ArrayList<>();
            List<String> emb = new ArrayList<>();
            if (models.isArray()) {
                for (JsonNode m : models) {
                    String name = m.path("name").asText("");
                    if (name.isBlank()) continue;
                    String n = name.toLowerCase(Locale.ROOT);
                    if (n.contains("embed")) emb.add(name);
                    else llm.add(name);
                }
            }
            return new OllamaModelsResponse(llm, emb, "OK");
        } catch (Exception e) {
            return new OllamaModelsResponse(List.of(), List.of(), "Failed to fetch Ollama models: " + e.getMessage());
        }
    }
}
