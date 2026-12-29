package com.example.Analitik.ETL.extrcat.Transform;

import java.util.List;

public record TransformResult(
        List<TransformedRecord> successfulRecords,
        List<RejectedRecord> rejectedRecords
) {

    public int totalRecords() {
        return successfulRecords.size() + rejectedRecords.size();
    }

    public int successfulCount() {
        return successfulRecords.size();
    }

    public int rejectedCount() {
        return rejectedRecords.size();
    }
}