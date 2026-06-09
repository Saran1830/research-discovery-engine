package com.researchdiscovery.model;

import lombok.*;
import java.util.List;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class GraphNode {
    private String id;
    private String title;
    private List<String> authors;
    private int year;
    private double score;
    private int cluster;
    private String color;
}
