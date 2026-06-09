package com.researchdiscovery.controller;

import com.researchdiscovery.model.Paper;
import com.researchdiscovery.repository.PaperRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/papers")
@RequiredArgsConstructor
public class PaperController {

    private final PaperRepository paperRepository;

    @GetMapping
    public ResponseEntity<List<Paper>> list() {
        return ResponseEntity.ok(paperRepository.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Paper> get(@PathVariable String id) {
        return paperRepository.findById(id)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }
}
