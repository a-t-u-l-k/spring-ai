package com.example.rag.service;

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

@Service
public class OllamaRuntimeService {

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final ObjectMapper mapper = new ObjectMapper();

    public String generate(String model, String system, String prompt) {
        try {
            String body = mapper.createObjectNode()
                    .put("model", model)
                    .put("system", system)
                    .put("prompt", prompt)
                    .put("stream", false)
                    .toString();
            HttpRequest req = HttpRequest.newBuilder(URI.create("http://localhost:11434/api/generate"))
                    .timeout(Duration.ofSeconds(40))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() >= 300) return null;
            JsonNode root = mapper.readTree(res.body());
            return root.path("response").asText(null);
        } catch (Exception e) {
            return null;
        }
    }

    public List<Double> embed(String model, String text) {
        try {
            String body = mapper.createObjectNode()
                    .put("model", model)
                    .put("prompt", text)
                    .toString();
            HttpRequest req = HttpRequest.newBuilder(URI.create("http://localhost:11434/api/embeddings"))
                    .timeout(Duration.ofSeconds(20))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() >= 300) return List.of();
            JsonNode arr = mapper.readTree(res.body()).path("embedding");
            if (!arr.isArray()) return List.of();
            List<Double> out = new ArrayList<>();
            for (JsonNode n : arr) out.add(n.asDouble());
            return out;
        } catch (Exception e) {
            return List.of();
        }
    }
}
