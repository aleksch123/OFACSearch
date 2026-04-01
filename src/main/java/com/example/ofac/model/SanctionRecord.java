package com.example.ofac.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SanctionRecord {
    private String taxId;
    private String originalName;
    private String link;

    public SanctionRecord(String originalName, String taxId) {
        this.originalName = originalName;
        this.taxId = taxId;
        this.link = "";
    }
}