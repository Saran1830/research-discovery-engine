package com.researchdiscovery.model;

import lombok.*;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class GraphLink {
    private String source;
    private String target;
    private double weight;
}
