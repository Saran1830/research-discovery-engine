package com.researchdiscovery.client;

import com.researchdiscovery.model.Paper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class ArxivClient {

    private final RestTemplate restTemplate;

    private static final String ARXIV_URL =
        "https://export.arxiv.org/api/query?search_query={query}&max_results={max}&sortBy=relevance";

    public List<Paper> search(String query, int maxResults) {
        log.info("[ArxivClient] Querying arXiv: query='{}' max={}", query, maxResults);
        String encodedQuery = URLEncoder.encode(query, StandardCharsets.UTF_8);
        try {
            String xml = restTemplate.getForObject(
                ARXIV_URL, String.class,
                Map.of("query", encodedQuery, "max", maxResults));
            return parseAtomFeed(xml);
        } catch (Exception e) {
            log.error("[ArxivClient] Failed to fetch from arXiv: {}", e.getMessage());
            throw new RuntimeException("arXiv API unavailable: " + e.getMessage(), e);
        }
    }

    private List<Paper> parseAtomFeed(String xml) {
        if (xml == null || xml.isBlank()) {
            log.warn("[ArxivClient] Received empty response from arXiv");
            return List.of();
        }
        try {
            // Prevent XXE attacks by disabling external entity and DOCTYPE processing
            var factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setExpandEntityReferences(false);

            var doc = factory.newDocumentBuilder()
                .parse(new InputSource(new StringReader(xml)));
            var entries = doc.getElementsByTagName("entry");
            var papers = new ArrayList<Paper>();
            for (int i = 0; i < entries.getLength(); i++) {
                var entry = (Element) entries.item(i);
                try {
                    String idFull    = getText(entry, "id");
                    String id        = idFull.contains("/abs/") ? idFull.split("/abs/")[1] : idFull;
                    String published = getText(entry, "published");
                    int year = parseYear(published);
                    papers.add(Paper.builder()
                        .id(id)
                        .title(getText(entry, "title").trim().replaceAll("\\s+", " "))
                        .abstractText(getText(entry, "summary").trim())
                        .url(idFull)
                        .year(year)
                        .authors(getAuthors(entry))
                        .build());
                } catch (Exception e) {
                    log.warn("[ArxivClient] Skipping malformed entry #{}: {}", i, e.getMessage());
                }
            }
            log.info("[ArxivClient] Parsed {} papers from feed", papers.size());
            return papers;
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse arXiv Atom feed", e);
        }
    }

    private int parseYear(String published) {
        if (published == null || published.length() < 4) return 2020;
        try {
            return Integer.parseInt(published.substring(0, 4));
        } catch (NumberFormatException e) {
            return 2020;
        }
    }

    private String getText(Element parent, String tagName) {
        NodeList nodes = parent.getElementsByTagName(tagName);
        if (nodes.getLength() == 0) return "";
        String text = nodes.item(0).getTextContent();
        return text != null ? text : "";
    }

    private List<String> getAuthors(Element entry) {
        NodeList authorNodes = entry.getElementsByTagName("author");
        List<String> authors = new ArrayList<>();
        for (int i = 0; i < authorNodes.getLength(); i++) {
            Element author = (Element) authorNodes.item(i);
            NodeList names = author.getElementsByTagName("name");
            if (names.getLength() > 0) {
                authors.add(names.item(0).getTextContent());
            }
        }
        return authors;
    }
}
