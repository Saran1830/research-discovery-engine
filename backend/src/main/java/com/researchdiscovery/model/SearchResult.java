package com.researchdiscovery.model;

import lombok.*;
import java.util.List;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class SearchResult {
    private List<RankedPaper> papers;
    private ReadingPath readingPath;
    private GraphData graph;
    private String runId;
}
