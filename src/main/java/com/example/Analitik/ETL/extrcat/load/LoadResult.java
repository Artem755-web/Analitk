package com.example.Analitik.ETL.extrcat.load;

import java.util.List;

public record LoadResult(
        int totalRecords,
        int savedRecords,
        int skippedRecords,
        int failedRecords,
        List<LoadError> errors
) {

    public boolean isSuccessful() {
        return failedRecords == 0;
    }

    public boolean isPartiallySuccessful() {
        return savedRecords > 0 && failedRecords > 0;
    }

    public double successRate() {
        if (totalRecords == 0) {
            return 0;
        }

        return (double) savedRecords / totalRecords * 100;
    }
}
