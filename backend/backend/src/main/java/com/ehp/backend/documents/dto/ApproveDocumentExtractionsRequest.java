package com.ehp.backend.documents.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter @Setter
public class ApproveDocumentExtractionsRequest {
    @NotEmpty
    @Size(max = 100)
    private List<Long> extractionIds;
}
