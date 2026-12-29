package com.example.Analitik.ETL.extrcat.Transform;


import com.example.Analitik.ETL.extrcat.Transform.RejectedRecord;
import com.example.Analitik.ETL.extrcat.Transform.TransformResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class FinancialDataTransformService {

    private final FinancialDataTransformer transformer;

    public TransformResult transformAll(
            List<RawFinancialRecord> records
    ) {

        if (records == null) {
            throw new IllegalArgumentException(
                    "Records cannot be null"
            );
        }

        List<TransformedRecord> successful = new ArrayList<>();
        List<RejectedRecord> rejected = new ArrayList<>();

        for (RawFinancialRecord raw : records) {

            try {
                successful.add(transformer.transform(raw));

            } catch (Exception e) {

                rejected.add(new RejectedRecord(
                        raw == null ? null : raw.recordId(),
                        raw,
                        List.of(
                                e.getMessage() == null
                                        ? "Unknown transformation error"
                                        : e.getMessage()
                        )
                ));
            }
        }

        return new TransformResult(
                successful,
                rejected
        );
    }
}
