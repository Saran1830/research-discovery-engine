package com.researchdiscovery.agent;

import com.researchdiscovery.client.ChromaClient;
import com.researchdiscovery.client.SidecarClient;
import com.researchdiscovery.model.Paper;
import com.researchdiscovery.model.RankedPaper;
import com.researchdiscovery.repository.PaperRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.IntStream;

@Component
@RequiredArgsConstructor
@Slf4j
public class RankerAgent {

    private final SidecarClient sidecarClient;
    private final ChromaClient  chromaClient;
    private final PaperRepository paperRepository;

    public List<RankedPaper> run(String query, List<Paper> papers) {
        log.info("[RankerAgent] Ranking {} papers for query: {}", papers.size(), query);

        // 1. Embed all papers and upsert to ChromaDB
        List<String> texts = papers.stream()
            .map(p -> {
                String abs = p.getAbstractText() != null ? p.getAbstractText() : "";
                return p.getTitle() + ". " + abs.substring(0, Math.min(500, abs.length()));
            })
            .toList();
        List<List<Double>> embeddings = sidecarClient.embed(texts);
        chromaClient.upsert(papers, embeddings);

        // 2. Bi-encoder retrieval from ChromaDB
        List<Double> queryEmbedding = sidecarClient.embed(List.of(query)).get(0);
        List<Paper> candidates = chromaClient.search(queryEmbedding, 20);

        // Fallback: if ChromaDB returns empty (e.g. not running), use fetched papers directly
        if (candidates.isEmpty()) {
            candidates = papers;
        }

        // Enrich candidates with full abstract from repo if needed
        List<Paper> enriched = candidates.stream().map(c -> {
            if (c.getAbstractText() == null || c.getAbstractText().isBlank()) {
                return paperRepository.findById(c.getId()).orElse(c);
            }
            return c;
        }).toList();

        // 3. Cross-encoder reranking
        List<String> passages = enriched.stream()
            .map(p -> p.getAbstractText() != null ? p.getAbstractText() : p.getTitle())
            .toList();
        List<Double> scores = sidecarClient.rerank(query, passages);

        // 4. Embed candidates for graph building
        List<String> candidateTexts = enriched.stream()
            .map(p -> p.getTitle() + ". " + (p.getAbstractText() != null ? p.getAbstractText() : ""))
            .toList();
        List<List<Double>> candidateEmbeddings = sidecarClient.embed(candidateTexts);

        // 5. Sort by score, take top-5
        int limit = Math.min(5, enriched.size());
        List<Integer> sortedIndices = IntStream.range(0, enriched.size())
            .boxed()
            .sorted((a, b) -> Double.compare(scores.get(b), scores.get(a)))
            .limit(limit)
            .toList();

        return IntStream.range(0, sortedIndices.size())
            .mapToObj(rank -> {
                int i = sortedIndices.get(rank);
                Paper p = enriched.get(i);
                return RankedPaper.builder()
                    .id(p.getId())
                    .title(p.getTitle())
                    .authors(p.getAuthors() != null ? p.getAuthors() : List.of())
                    .abstractText(p.getAbstractText())
                    .year(p.getYear())
                    .url(p.getUrl())
                    .score(scores.get(i))
                    .rank(rank + 1)
                    .embedding(candidateEmbeddings.get(i))
                    .build();
            })
            .toList();
    }

    public List<RankedPaper> findSimilar(String paperId) {
        return paperRepository.findById(paperId)
            .map(paper -> {
                String text = paper.getTitle() + ". " + paper.getAbstractText();
                List<Double> embedding = sidecarClient.embed(List.of(text)).get(0);
                List<Paper> similar = chromaClient.search(embedding, 6).stream()
                    .filter(p -> !p.getId().equals(paperId))
                    .limit(5)
                    .toList();
                List<String> passages = similar.stream()
                    .map(p -> p.getAbstractText() != null ? p.getAbstractText() : p.getTitle())
                    .toList();
                List<Double> scores = sidecarClient.rerank(paper.getTitle(), passages);
                return IntStream.range(0, similar.size())
                    .mapToObj(i -> RankedPaper.builder()
                        .id(similar.get(i).getId())
                        .title(similar.get(i).getTitle())
                        .authors(similar.get(i).getAuthors() != null ? similar.get(i).getAuthors() : List.of())
                        .abstractText(similar.get(i).getAbstractText())
                        .year(similar.get(i).getYear())
                        .url(similar.get(i).getUrl())
                        .score(scores.get(i))
                        .rank(i + 1)
                        .build())
                    .toList();
            })
            .orElse(List.of());
    }
}
