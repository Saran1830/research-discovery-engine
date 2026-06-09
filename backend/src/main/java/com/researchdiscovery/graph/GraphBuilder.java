package com.researchdiscovery.graph;

import com.researchdiscovery.client.SidecarClient;
import com.researchdiscovery.model.GraphData;
import com.researchdiscovery.model.GraphLink;
import com.researchdiscovery.model.GraphNode;
import com.researchdiscovery.model.RankedPaper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

@Component
@RequiredArgsConstructor
@Slf4j
public class GraphBuilder {

    private final SidecarClient sidecarClient;

    private static final String[] CLUSTER_COLORS = {
        "#2E86AB", "#A23B72", "#F18F01", "#1A3A5C"
    };

    @Value("${app.graph-edge-threshold}")
    private double edgeThreshold;

    public GraphData build(List<RankedPaper> papers) {
        if (papers.isEmpty()) return GraphData.builder().nodes(List.of()).links(List.of()).build();
        log.info("[GraphBuilder] Building graph for {} papers", papers.size());

        List<List<Double>> embeddings = papers.stream()
            .map(RankedPaper::getEmbedding)
            .toList();

        SidecarClient.GraphDataRaw raw = sidecarClient.computeGraphData(embeddings, 4);

        List<GraphNode> nodes = IntStream.range(0, papers.size())
            .mapToObj(i -> {
                int cluster = (raw != null && raw.clusters() != null && i < raw.clusters().size())
                    ? raw.clusters().get(i) : i % 4;
                return GraphNode.builder()
                    .id(papers.get(i).getId())
                    .title(papers.get(i).getTitle())
                    .authors(papers.get(i).getAuthors())
                    .year(papers.get(i).getYear())
                    .score(papers.get(i).getScore())
                    .cluster(cluster)
                    .color(CLUSTER_COLORS[cluster % CLUSTER_COLORS.length])
                    .build();
            })
            .toList();

        List<GraphLink> links = new ArrayList<>();
        if (raw != null && raw.similarityMatrix() != null) {
            for (int i = 0; i < papers.size(); i++) {
                for (int j = i + 1; j < papers.size(); j++) {
                    double weight = raw.similarityMatrix().get(i).get(j);
                    if (weight >= edgeThreshold) {
                        links.add(GraphLink.builder()
                            .source(papers.get(i).getId())
                            .target(papers.get(j).getId())
                            .weight(weight)
                            .build());
                    }
                }
            }
        }

        return GraphData.builder().nodes(nodes).links(links).build();
    }
}
