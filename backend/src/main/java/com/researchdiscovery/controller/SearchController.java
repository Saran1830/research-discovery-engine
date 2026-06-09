package com.researchdiscovery.controller;

import com.researchdiscovery.agent.PipelineOrchestrator;
import com.researchdiscovery.model.RankedPaper;
import com.researchdiscovery.model.SearchRequest;
import com.researchdiscovery.model.SearchResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Validated
public class SearchController {

    private final PipelineOrchestrator orchestrator;

    @PostMapping("/search")
    public ResponseEntity<SearchResult> search(@RequestBody @Valid SearchRequest req) {
        SearchResult result = orchestrator.run(req.getQuery());
        return ResponseEntity.ok(result);
    }

    @GetMapping("/similar/{paperId}")
    public ResponseEntity<List<RankedPaper>> similar(
            @PathVariable
            @NotBlank(message = "paperId must not be blank")
            @Size(max = 100, message = "paperId too long")
            String paperId) {
        return ResponseEntity.ok(orchestrator.findSimilar(paperId));
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "ok"));
    }
}
