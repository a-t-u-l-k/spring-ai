package com.example.rag.service;

import com.example.rag.model.SqlQueryResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class SqlConsoleService {

    private final JdbcTemplate jdbcTemplate;
    private final RetrievalStore retrievalStore;
    private final InMemoryRetrievalStore inMemoryRetrievalStore;

    public SqlConsoleService(JdbcTemplate jdbcTemplate,
                             RetrievalStore retrievalStore,
                             InMemoryRetrievalStore inMemoryRetrievalStore) {
        this.jdbcTemplate = jdbcTemplate;
        this.retrievalStore = retrievalStore;
        this.inMemoryRetrievalStore = inMemoryRetrievalStore;
    }

    public SqlQueryResponse runReadOnlyQuery(String sql, Integer limit) {
        String raw = sql == null ? "" : sql.trim();
        if (raw.isBlank()) {
            return new SqlQueryResponse(false, "SQL cannot be empty", List.of(), List.of());
        }

        String normalized = raw.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        if (!normalized.startsWith("select ")) {
            return new SqlQueryResponse(false, "Only SELECT queries are allowed", List.of(), List.of());
        }
        if (normalized.contains(";") || normalized.contains("--") || normalized.contains("/*")
                || normalized.contains(" insert ") || normalized.contains(" update ")
                || normalized.contains(" delete ") || normalized.contains(" merge ")
                || normalized.contains(" drop ") || normalized.contains(" alter ")
                || normalized.contains(" truncate ")) {
            return new SqlQueryResponse(false, "Unsafe SQL detected. Only single read-only SELECT is permitted.", List.of(), List.of());
        }

        // Restrict to known demo table(s)
        if (!normalized.contains(" from rag_chunks")) {
            return new SqlQueryResponse(false, "Only queries on table RAG_CHUNKS are allowed in this console.", List.of(), List.of());
        }

        int rowLimit = (limit == null || limit <= 0) ? 50 : Math.min(limit, 200);

        if ("in-memory".equalsIgnoreCase(retrievalStore.storeType())) {
            return runInMemorySql(raw, normalized, rowLimit);
        }

        String wrapped = "SELECT * FROM (" + raw + ") t WHERE ROWNUM <= " + rowLimit;

        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(wrapped);
            List<String> columns = rows.isEmpty() ? List.of() : new ArrayList<>(rows.get(0).keySet());
            return new SqlQueryResponse(true, "Query executed", columns, rows);
        } catch (Exception e) {
            return new SqlQueryResponse(false, "SQL execution error: " + e.getMessage(), List.of(), List.of());
        }
    }

    private SqlQueryResponse runInMemorySql(String raw, String normalized, int rowLimit) {
        List<Map<String, Object>> baseRows = new ArrayList<>(inMemoryRetrievalStore.snapshotRows());

        // WHERE source/category = '...'
        Matcher whereSource = Pattern.compile("where\\s+source\\s*=\\s*'([^']+)'", Pattern.CASE_INSENSITIVE).matcher(raw);
        if (whereSource.find()) {
            String val = whereSource.group(1).toLowerCase(Locale.ROOT);
            baseRows = baseRows.stream().filter(r -> String.valueOf(r.get("source")).toLowerCase(Locale.ROOT).equals(val)).toList();
        }
        Matcher whereCategory = Pattern.compile("where\\s+category\\s*=\\s*'([^']+)'", Pattern.CASE_INSENSITIVE).matcher(raw);
        if (whereCategory.find()) {
            String val = whereCategory.group(1).toLowerCase(Locale.ROOT);
            baseRows = baseRows.stream().filter(r -> String.valueOf(r.get("category")).toLowerCase(Locale.ROOT).equals(val)).toList();
        }

        if (normalized.contains("group by source")) {
            Map<String, Integer> countBySource = new LinkedHashMap<>();
            for (Map<String, Object> r : baseRows) {
                String k = String.valueOf(r.get("source"));
                countBySource.put(k, countBySource.getOrDefault(k, 0) + 1);
            }
            List<Map<String, Object>> out = countBySource.entrySet().stream().map(e -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("SOURCE", e.getKey());
                m.put("CHUNK_COUNT", e.getValue());
                return m;
            }).sorted((a, b) -> Integer.compare((int) b.get("CHUNK_COUNT"), (int) a.get("CHUNK_COUNT")))
                    .limit(rowLimit).toList();
            return new SqlQueryResponse(true, "In-memory SQL emulation", List.of("SOURCE", "CHUNK_COUNT"), out);
        }

        if (normalized.contains("group by category")) {
            Map<String, Integer> countByCategory = new LinkedHashMap<>();
            for (Map<String, Object> r : baseRows) {
                String k = String.valueOf(r.get("category"));
                countByCategory.put(k, countByCategory.getOrDefault(k, 0) + 1);
            }
            List<Map<String, Object>> out = countByCategory.entrySet().stream().map(e -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("CATEGORY", e.getKey());
                        m.put("CNT", e.getValue());
                        return m;
                    }).sorted((a, b) -> Integer.compare((int) b.get("CNT"), (int) a.get("CNT")))
                    .limit(rowLimit).toList();
            return new SqlQueryResponse(true, "In-memory SQL emulation", List.of("CATEGORY", "CNT"), out);
        }

        List<Map<String, Object>> projected = new ArrayList<>();
        if (normalized.contains("substr(content,1,160) as snippet")) {
            for (Map<String, Object> r : baseRows) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("ID", r.get("id"));
                m.put("SOURCE", r.get("source"));
                String c = String.valueOf(r.get("content"));
                m.put("SNIPPET", c.substring(0, Math.min(160, c.length())));
                projected.add(m);
            }
            return new SqlQueryResponse(true, "In-memory SQL emulation", List.of("ID", "SOURCE", "SNIPPET"), projected.stream().limit(rowLimit).toList());
        }

        String selectPart = raw.substring(raw.toLowerCase(Locale.ROOT).indexOf("select") + 6,
                raw.toLowerCase(Locale.ROOT).indexOf("from")).trim();

        // Handle COUNT(*) style aggregation
        String selectPartNorm = selectPart.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        if (selectPartNorm.startsWith("count(*)")) {
            String colName = "COUNT(*)";
            Matcher m = Pattern.compile("count\\(\\*\\)\\s+as\\s+([a-zA-Z0-9_]+)", Pattern.CASE_INSENSITIVE).matcher(selectPart);
            if (m.find()) {
                colName = m.group(1).toUpperCase(Locale.ROOT);
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put(colName, baseRows.size());
            return new SqlQueryResponse(true, "In-memory SQL emulation", List.of(colName), List.of(row));
        }

        boolean selectAll = selectPart.equals("*");
        List<String> cols = selectAll ? List.of("ID", "CONTENT", "SOURCE", "TITLE", "CATEGORY") :
                List.of(selectPart.split(",")).stream().map(String::trim).map(s -> s.toUpperCase(Locale.ROOT)).toList();

        for (Map<String, Object> r : baseRows) {
            Map<String, Object> m = new LinkedHashMap<>();
            if (selectAll) {
                m.put("ID", r.get("id"));
                m.put("CONTENT", r.get("content"));
                m.put("SOURCE", r.get("source"));
                m.put("TITLE", r.get("title"));
                m.put("CATEGORY", r.get("category"));
            } else {
                for (String col : cols) {
                    String key = col.toLowerCase(Locale.ROOT).replace(" as ", " ").split(" ")[0];
                    m.put(col, r.getOrDefault(key, null));
                }
            }
            projected.add(m);
        }
        return new SqlQueryResponse(true, "In-memory SQL emulation", cols, projected.stream().limit(rowLimit).toList());
    }
}
