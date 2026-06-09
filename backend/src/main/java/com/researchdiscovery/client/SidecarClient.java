package com.researchdiscovery.client;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class SidecarClient {

    private final RestTemplate restTemplate;

    @Value("${app.sidecar-url}")
    private String sidecarUrl;

    public List<List<Double>> embed(List<String> texts) {
        log.debug("[SidecarClient] Embedding {} texts", texts.size());
        try {
            var req = Map.of("texts", texts);
            var res = restTemplate.postForObject(sidecarUrl + "/embed", req, EmbedResponse.class);
            if (res == null || res.embeddings() == null) {
                throw new RuntimeException("Sidecar /embed returned null response");
            }
            return res.embeddings();
        } catch (ResourceAccessException e) {
            log.error("[SidecarClient] Cannot reach sidecar at {}: {}", sidecarUrl, e.getMessage());
            throw new RuntimeException("Embedding sidecar is unavailable. Is it running at " + sidecarUrl + "?", e);
        }
    }

    public List<Double> rerank(String query, List<String> passages) {
        log.debug("[SidecarClient] Reranking {} passages", passages.size());
        try {
            var req = Map.of("query", query, "passages", passages);
            var res = restTemplate.postForObject(sidecarUrl + "/rerank", req, RerankResponse.class);
            if (res == null || res.scores() == null) {
                throw new RuntimeException("Sidecar /rerank returned null response");
            }
            return res.scores();
        } catch (ResourceAccessException e) {
            log.error("[SidecarClient] Cannot reach sidecar at {}: {}", sidecarUrl, e.getMessage());
            throw new RuntimeException("Embedding sidecar is unavailable.", e);
        }
    }

    public GraphDataRaw computeGraphData(List<List<Double>> embeddings, int nClusters) {
        log.debug("[SidecarClient] Computing graph data for {} embeddings, k={}", embeddings.size(), nClusters);
        try {
            var req = Map.of("embeddings", embeddings, "n_clusters", nClusters);
            return restTemplate.postForObject(sidecarUrl + "/graph-data", req, GraphDataRaw.class);
        } catch (ResourceAccessException e) {
            log.warn("[SidecarClient] Graph-data call failed (non-fatal): {}", e.getMessage());
            return null;
        }
    }

    public record EmbedResponse(List<List<Double>> embeddings) {}
    public record RerankResponse(List<Double> scores) {}
    public record GraphDataRaw(List<Integer> clusters, List<List<Double>> similarityMatrix) {}
}
