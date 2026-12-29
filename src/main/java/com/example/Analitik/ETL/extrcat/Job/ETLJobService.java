package com.example.Analitik.ETL.extrcat.Job;


import com.example.Analitik.ETL.extrcat.Transform.RawFinancialRecord;
import com.example.Analitik.ETL.extrcat.Transform.TransformResult;
import com.example.Analitik.ETL.extrcat.Transform.TransformedRecord;
import com.example.Analitik.ETL.extrcat.Transform.FinancialDataTransformService;

import com.example.Analitik.ETL.extrcat.Validation.FinancialRecordValidator;

import com.example.Analitik.ETL.extrcat.load.FinancialDataLoader;
import com.example.Analitik.ETL.extrcat.load.LoadResult;

import com.example.Analitik.ETL.extrcat.Exception.ETLException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class ETLJobService {

    private final FinancialDataTransformService transformService;

    private final FinancialRecordValidator validator;

    private final FinancialDataLoader dataLoader;


    public ETLJobResult execute(
            List<RawFinancialRecord> rawRecords,
            Long companyId
    ) {

        String jobId = UUID.randomUUID().toString();

        LocalDateTime startedAt = LocalDateTime.now();

        log.info(
                "ETL job started. Job ID: {}, Company ID: {}",
                jobId,
                companyId
        );

        if (rawRecords == null) {
            throw new ETLException(
                    "Raw records cannot be null"
            );
        }

        if (companyId == null) {
            throw new ETLException(
                    "Company ID cannot be null"
            );
        }

        List<String> errors = new ArrayList<>();

        int totalRecords = rawRecords.size();

        try {

            // STEP 1: TRANSFORM

            TransformResult transformResult =
                    transformService.transformAll(rawRecords);

            int transformedRecords =
                    transformResult.successfulCount();

            // Collect transformation errors.

            transformResult.rejectedRecords().forEach(
                    rejected -> errors.add(
                            "Transformation failed for record " +
                                    rejected.recordId() +
                                    ": " +
                                    String.join(", ", rejected.errors())
                    )
            );


            // STEP 2: VALIDATION

            List<TransformedRecord> validRecords =
                    new ArrayList<>();

            int validationFailed = 0;

            for (TransformedRecord record :
                    transformResult.successfulRecords()) {

                List<String> validationErrors =
                        validator.validate(record);

                if (validationErrors.isEmpty()) {

                    validRecords.add(record);

                } else {

                    validationFailed++;

                    errors.add(
                            "Validation failed for record " +
                                    record.recordId() +
                                    ": " +
                                    String.join(", ", validationErrors)
                    );
                }
            }


            // STEP 3: LOAD

            LoadResult loadResult =
                    dataLoader.loadAll(
                            validRecords,
                            companyId
                    );


            // STEP 4: COLLECT LOAD ERRORS

            loadResult.errors().forEach(
                    error -> errors.add(
                            "Loading failed for record " +
                                    error.recordId() +
                                    ": " +
                                    error.message()
                    )
            );


            // STEP 5: CALCULATE RESULTS

            int failedRecords =
                    transformResult.rejectedCount()
                            + validationFailed
                            + loadResult.failedRecords();

            int skippedRecords =
                    loadResult.skippedRecords();

            LocalDateTime finishedAt = LocalDateTime.now();

            long duration = Duration.between(
                    startedAt,
                    finishedAt
            ).toMillis();


            String status;

            if (failedRecords == 0) {

                status = "COMPLETED";

            } else if (loadResult.savedRecords() > 0) {

                status = "COMPLETED_WITH_ERRORS";

            } else {

                status = "FAILED";
            }


            log.info(
                    "ETL job finished. Job ID: {}, Status: {}, " +
                            "Total: {}, Loaded: {}, Failed: {}",
                    jobId,
                    status,
                    totalRecords,
                    loadResult.savedRecords(),
                    failedRecords
            );


            return new ETLJobResult(
                    jobId,
                    status,
                    totalRecords,
                    totalRecords,
                    transformedRecords,
                    loadResult.savedRecords(),
                    skippedRecords,
                    failedRecords,
                    startedAt,
                    finishedAt,
                    duration,
                    errors
            );

        } catch (Exception e) {

            log.error(
                    "ETL job failed. Job ID: {}",
                    jobId,
                    e
            );

            throw new ETLException(
                    "ETL job execution failed: " + jobId,
                    e
            );
        }
    }
}
