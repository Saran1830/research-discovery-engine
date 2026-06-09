package com.researchdiscovery.model;

import lombok.*;
import java.util.List;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class RankedPaper {
    private String id;
    private String title;
    private List<String> authors;
    private String abstractText;
    private int year;
    private String url;
    private double score;
    private int rank;
    private List<Double> embedding;
}
