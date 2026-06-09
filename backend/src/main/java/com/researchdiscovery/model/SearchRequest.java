package com.researchdiscovery.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SearchRequest {

    @NotBlank(message = "query must not be blank")
    @Size(min = 2, max = 500, message = "query must be between 2 and 500 characters")
    private String query;
}
