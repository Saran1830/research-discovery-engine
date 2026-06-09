package com.researchdiscovery.agent;

import com.researchdiscovery.client.ArxivClient;
import com.researchdiscovery.model.Paper;
import com.researchdiscovery.repository.PaperRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class FetcherAgent {

    private final ArxivClient arxivClient;
    private final PaperRepository paperRepository;

    @Value("${app.arxiv-max-results}")
    private int maxResults;

    public List<Paper> run(String query) {
        log.info("[FetcherAgent] Fetching arXiv for: {}", query);
        List<Paper> papers = arxivClient.search(query, maxResults);
        paperRepository.saveAll(papers);
        return papers;
    }
}
