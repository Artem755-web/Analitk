package com.example.Analitik.ETL.extrcat.Transform;


import java.util.List;

public record RejectedRecord(
        String recordId,
        RawFinancialRecord rawData,
        List<String> errors
) {
}
