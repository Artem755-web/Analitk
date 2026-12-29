package com.example.Analitik.ETL.extrcat.load;

public record LoadError(
        String recordId,
        String message
) {
}