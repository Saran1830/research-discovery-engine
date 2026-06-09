package com.researchdiscovery;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@TestPropertySource(properties = {
    "app.groq-api-key=",
    "app.langsmith-api-key=",
    "app.sidecar-url=http://localhost:9999",
    "app.chroma-url=http://localhost:9998",
    "app.cors-origins=http://localhost:3000"
})
class ResearchDiscoveryApplicationTests {

    @Test
    void contextLoads() {
    }
}
