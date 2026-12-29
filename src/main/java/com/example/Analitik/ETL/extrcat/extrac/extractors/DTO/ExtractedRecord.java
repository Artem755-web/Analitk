package com.example.Analitik.ETL.extrcat.extrac.extractors.DTO;

import com.example.Analitik.ETL.extrcat.extrac.extractors.enums.SourceType;

import java.util.Map;

public record ExtractedRecord(
        String sourceId,
        SourceType sourceType,
        Map<String, Object> data
) {

}
