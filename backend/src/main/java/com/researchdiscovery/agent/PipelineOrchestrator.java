package com.researchdiscovery.agent;

import com.researchdiscovery.client.LangSmithClient;
import com.researchdiscovery.graph.GraphBuilder;
import com.researchdiscovery.model.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PipelineOrchestrator {

    private final FetcherAgent   fetcherAgent;
    private final RankerAgent    rankerAgent;
    private final ExplainerAgent explainerAgent;
    private final GraphBuilder   graphBuilder;
    private final LangSmithClient langSmith;

    public SearchResult run(String query) {
        String runId = UUID.randomUUID().toString();
        log.info("[Pipeline] Starting run {} for query: {}", runId, query);
        long start = System.currentTimeMillis();

        try {
            List<Paper>       papers      = fetcherAgent.run(query);
            List<RankedPaper> ranked      = rankerAgent.run(query, papers);
            GraphData         graph       = graphBuilder.build(ranked);
            ReadingPath       readingPath = explainerAgent.run(query, ranked);

            long elapsed = System.currentTimeMillis() - start;
            log.info("[Pipeline] Run {} completed in {}ms", runId, elapsed);
            langSmith.trace(runId, query, ranked, elapsed);

            return SearchResult.builder()
                .papers(ranked)
                .readingPath(readingPath)
                .graph(graph)
                .runId(runId)
                .build();

        } catch (Exception e) {
            log.error("[Pipeline] Run {} failed: {}", runId, e.getMessage(), e);
            throw new RuntimeException("Pipeline failed for query: " + query, e);
        }
    }

    public List<RankedPaper> findSimilar(String paperId) {
        return rankerAgent.findSimilar(paperId);
    }
}
