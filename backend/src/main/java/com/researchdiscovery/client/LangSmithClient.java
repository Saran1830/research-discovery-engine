package com.researchdiscovery.client;

import com.researchdiscovery.model.RankedPaper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class LangSmithClient {

    private final RestTemplate restTemplate;

    @Value("${app.langsmith-api-key:}")
    private String apiKey;

    @Value("${app.langsmith-project:research-discovery}")
    private String project;

    private static final String API_URL = "https://api.smith.langchain.com";

    public void trace(String runId, String query, List<RankedPaper> results, long elapsedMs) {
        if (apiKey == null || apiKey.isBlank()) return;
        try {
            var body = Map.of(
                "id",           runId,
                "name",         "research_pipeline",
                "run_type",     "chain",
                "inputs",       Map.of("query", query),
                "outputs",      Map.of(
                    "paper_count", results.size(),
                    "top_score",   results.isEmpty() ? 0 : results.get(0).getScore()),
                "start_time",   Instant.now().minusMillis(elapsedMs).toString(),
                "end_time",     Instant.now().toString(),
                "project_name", project
            );
            restTemplate.postForObject(API_URL + "/runs", body, Void.class);
            log.debug("[LangSmithClient] Trace sent for run {}", runId);
        } catch (Exception e) {
            log.warn("[LangSmithClient] Trace failed (non-fatal) for run {}: {}", runId, e.getMessage());
        }
    }
}
