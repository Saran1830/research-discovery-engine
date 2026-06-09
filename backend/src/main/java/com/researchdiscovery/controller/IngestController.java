package com.researchdiscovery.controller;

import com.researchdiscovery.agent.FetcherAgent;
import com.researchdiscovery.model.Paper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ingest")
@RequiredArgsConstructor
@Validated
public class IngestController {

    private final FetcherAgent fetcherAgent;

    @PostMapping
    public ResponseEntity<Map<String, Object>> ingest(@RequestBody @Valid IngestRequest request) {
        List<Paper> papers = fetcherAgent.run(request.getQuery());
        return ResponseEntity.ok(Map.of("ingested", papers.size(), "query", request.getQuery()));
    }

    @Data
    public static class IngestRequest {
        @NotBlank(message = "query must not be blank")
        @Size(min = 2, max = 500, message = "query must be between 2 and 500 characters")
        private String query;
    }
}
