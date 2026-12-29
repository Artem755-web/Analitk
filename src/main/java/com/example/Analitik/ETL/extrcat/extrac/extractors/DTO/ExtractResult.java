package com.example.Analitik.ETL.extrcat.extrac.extractors.DTO;

import com.example.Analitik.ETL.extrcat.extrac.extractors.enums.SourceType;

import java.time.LocalDateTime;
import java.util.List;

public record ExtractResult(
        SourceType sourceType,
        String sourceName,
        int extractedCount,
        List<ExtractedRecord> records,
        LocalDateTime extractedAt
) {
}
