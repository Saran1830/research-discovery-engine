package com.researchdiscovery.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.researchdiscovery.client.AnthropicClient;
import com.researchdiscovery.model.RankedPaper;
import com.researchdiscovery.model.ReadingPath;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class ExplainerAgent {

    private final AnthropicClient anthropicClient;
    private final ObjectMapper    objectMapper;

    private static final String SYSTEM = """
        You are a research advisor. Given a query and ranked papers,
        produce ONLY valid JSON matching exactly:
        {
          "start_here": { "paper_id": "string", "title": "string" },
          "why": "string",
          "then_read": [{ "paper_id": "string", "title": "string", "reason": "string" }],
          "advanced":  [{ "paper_id": "string", "title": "string" }]
        }
        """;

    public ReadingPath run(String query, List<RankedPaper> papers) {
        log.info("[ExplainerAgent] Generating reading path for: {}", query);
        if (papers.isEmpty()) return ReadingPath.fallback(papers);

        String papersJson = papers.stream()
            .map(p -> "- ID: %s | Title: %s | Abstract: %s"
                .formatted(p.getId(), p.getTitle(),
                           p.getAbstractText() != null
                               ? p.getAbstractText().substring(0, Math.min(300, p.getAbstractText().length()))
                               : ""))
            .collect(Collectors.joining("\n"));

        String userMsg = "Query: %s\n\nPapers:\n%s".formatted(query, papersJson);

        try {
            String json = anthropicClient.complete(SYSTEM, userMsg);
            if (json == null || json.isBlank()) {
                log.warn("[ExplainerAgent] LLM returned empty response, using fallback");
                return ReadingPath.fallback(papers);
            }
            // Strip markdown code fences if present
            json = json.replaceAll("```json\\s*", "").replaceAll("```\\s*", "").trim();
            return objectMapper.readValue(json, ReadingPath.class);
        } catch (Exception e) {
            log.warn("[ExplainerAgent] Reading path generation failed ({}), using fallback", e.getMessage());
            return ReadingPath.fallback(papers);
        }
    }
}
