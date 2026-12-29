package com.example.Analitik.ETL.extrcat.extrac.extractors;

import com.example.Analitik.ETL.extrcat.extrac.extractors.DTO.ExtractRequest;
import com.example.Analitik.ETL.extrcat.extrac.extractors.DTO.ExtractedRecord;
import com.example.Analitik.ETL.extrcat.extrac.extractors.enums.SourceType;

import java.util.List;

public interface DataSourceExtractor {

    SourceType getSourceType();
    List<ExtractedRecord> extract(ExtractRequest request);
}
