package com.researchdiscovery.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.List;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
@Entity @Table(name = "papers")
public class Paper {
    @Id
    private String id;

    private String title;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "paper_authors", joinColumns = @JoinColumn(name = "paper_id"))
    @Column(name = "author")
    private List<String> authors;

    @Column(columnDefinition = "TEXT")
    private String abstractText;

    private int year;
    private String url;

    @CreationTimestamp
    private LocalDateTime ingestedAt;
}
