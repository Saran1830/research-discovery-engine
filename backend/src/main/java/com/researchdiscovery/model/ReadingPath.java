package com.researchdiscovery.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;
import java.util.List;
import java.util.Map;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class ReadingPath {

    @JsonProperty("start_here")
    private Map<String, String> startHere;

    private String why;

    @JsonProperty("then_read")
    private List<Map<String, String>> thenRead;

    private List<Map<String, String>> advanced;

    public static ReadingPath fallback(List<RankedPaper> papers) {
        if (papers.isEmpty()) {
            return ReadingPath.builder().why("No papers found.").build();
        }
        RankedPaper first = papers.get(0);
        return ReadingPath.builder()
            .startHere(Map.of("paper_id", first.getId(), "title", first.getTitle()))
            .why("This is the highest-ranked paper for your query.")
            .thenRead(papers.stream().skip(1).limit(3)
                .map(p -> Map.of("paper_id", p.getId(), "title", p.getTitle(), "reason", "Related paper"))
                .toList())
            .advanced(papers.stream().skip(4).limit(1)
                .map(p -> Map.of("paper_id", p.getId(), "title", p.getTitle()))
                .toList())
            .build();
    }
}
