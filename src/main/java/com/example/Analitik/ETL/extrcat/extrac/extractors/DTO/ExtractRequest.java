package com.example.Analitik.ETL.extrcat.extrac.extractors.DTO;


import com.example.Analitik.ETL.extrcat.extrac.extractors.enums.SourceType;

public record ExtractRequest(
        SourceType sourceType,
        String sourceName,
        String tableName,
        String endpoint,
        int limit,
        int offset
) {
}
