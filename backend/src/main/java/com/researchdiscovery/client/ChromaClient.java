package com.researchdiscovery.client;

import com.researchdiscovery.model.Paper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.*;

@Component
@RequiredArgsConstructor
@Slf4j
public class ChromaClient {

    private final RestTemplate restTemplate;

    @Value("${app.chroma-url}")
    private String chromaUrl;

    private static final String COLLECTION = "research_papers";

    public void ensureCollection() {
        try {
            var body = Map.of("name", COLLECTION, "metadata", Map.of());
            restTemplate.postForObject(chromaUrl + "/api/v1/collections", body, Void.class);
        } catch (Exception e) {
            // Collection may already exist
            log.debug("Collection creation skipped: {}", e.getMessage());
        }
    }

    public void upsert(List<Paper> papers, List<List<Double>> embeddings) {
        ensureCollection();
        var body = Map.of(
            "ids",        papers.stream().map(Paper::getId).toList(),
            "embeddings", embeddings,
            "documents",  papers.stream().map(p -> p.getTitle() + ". " + p.getAbstractText()).toList(),
            "metadatas",  papers.stream().map(p -> Map.of(
                "title", p.getTitle(),
                "year",  String.valueOf(p.getYear()),
                "url",   p.getUrl() != null ? p.getUrl() : ""
            )).toList()
        );
        restTemplate.postForObject(
            chromaUrl + "/api/v1/collections/" + COLLECTION + "/upsert", body, Void.class);
    }

    public List<Paper> search(List<Double> queryEmbedding, int k) {
        var body = Map.of(
            "query_embeddings", List.of(queryEmbedding),
            "n_results", k
        );
        try {
            var res = restTemplate.postForObject(
                chromaUrl + "/api/v1/collections/" + COLLECTION + "/query",
                body, ChromaQueryResponse.class);
            return parseChromaResponse(res);
        } catch (Exception e) {
            log.warn("ChromaDB search failed: {}", e.getMessage());
            return List.of();
        }
    }

    @SuppressWarnings("unchecked")
    private List<Paper> parseChromaResponse(ChromaQueryResponse res) {
        if (res == null || res.ids() == null || res.ids().isEmpty()) return List.of();
        List<String> ids = res.ids().get(0);
        List<Map<String, Object>> metas = res.metadatas() != null && !res.metadatas().isEmpty()
            ? res.metadatas().get(0) : List.of();
        List<Paper> papers = new ArrayList<>();
        for (int i = 0; i < ids.size(); i++) {
            Map<String, Object> meta = i < metas.size() ? metas.get(i) : Map.of();
            String yearStr = meta.getOrDefault("year", "2020").toString();
            int year;
            try { year = Integer.parseInt(yearStr); } catch (NumberFormatException e) { year = 2020; }
            papers.add(Paper.builder()
                .id(ids.get(i))
                .title(meta.getOrDefault("title", "").toString())
                .url(meta.getOrDefault("url", "").toString())
                .year(year)
                .authors(List.of())
                .abstractText("")
                .build());
        }
        return papers;
    }

    public record ChromaQueryResponse(
        List<List<String>> ids,
        List<List<Map<String, Object>>> metadatas
    ) {}
}
