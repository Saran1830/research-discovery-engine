package com.researchdiscovery.model;

import lombok.*;
import java.util.List;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class GraphData {
    private List<GraphNode> nodes;
    private List<GraphLink> links;
}
