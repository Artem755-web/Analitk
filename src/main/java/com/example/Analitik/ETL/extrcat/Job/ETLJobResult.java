package com.example.Analitik.ETL.extrcat.Job;


import java.time.LocalDateTime;
import java.util.List;

public record ETLJobResult(

        String jobId,

        String status,

        int totalRecords,

        int extractedRecords,

        int transformedRecords,

        int loadedRecords,

        int skippedRecords,

        int failedRecords,

        LocalDateTime startedAt,

        LocalDateTime finishedAt,

        long durationMillis,

        List<String> errors

) {

    public boolean isSuccessful() {
        return "COMPLETED".equals(status);
    }

    public boolean hasErrors() {
        return failedRecords > 0;
    }

    public double successRate() {

        if (totalRecords == 0) {
            return 0;
        }

        return (double) loadedRecords / totalRecords * 100;
    }
}
