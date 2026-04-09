package com.example.rag;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.nio.file.Files;
import java.nio.file.Path;

@SpringBootApplication
public class RagDemoApplication {
    public static void main(String[] args) {
        applyCodexApiKeyFallback();
        SpringApplication.run(RagDemoApplication.class, args);
    }

    private static void applyCodexApiKeyFallback() {
        String envKey = System.getenv("OPENAI_API_KEY");
        if (envKey != null && !envKey.isBlank()) {
            return;
        }
    }
}
