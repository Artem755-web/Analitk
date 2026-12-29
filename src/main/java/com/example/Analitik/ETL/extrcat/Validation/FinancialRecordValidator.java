package com.example.Analitik.ETL.extrcat.Validation;


import com.example.Analitik.ETL.extrcat.Transform.TransformedRecord;
import com.example.Analitik.entity.Type.categoryType;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Component
public class FinancialRecordValidator {

    public List<String> validate(TransformedRecord record) {

        List<String> errors = new ArrayList<>();

        if (record == null) {
            errors.add("Record cannot be null");
            return errors;
        }

        if (record.id() == null) {
            errors.add("Record ID cannot be null");
        }

        if (record.recordId() == null ||
                record.recordId().isBlank()) {
            errors.add("External record ID cannot be empty");
        }

        if (record.date() == null) {
            errors.add("Transaction date cannot be null");
        }

        if (record.amount() == null) {
            errors.add("Transaction amount cannot be null");
        } else if (record.amount().signum() <= 0) {
            errors.add("Transaction amount must be positive");
        }

        if (record.type() == null) {
            errors.add("Transaction type cannot be null");
        }

        if (record.currency() == null) {
            errors.add("Currency cannot be null");
        }

        if (record.description() == null ||
                record.description().isBlank()) {
            errors.add("Description cannot be empty");
        }

        if (record.category() == null ||
                record.category().isBlank()) {
            errors.add("Category cannot be empty");
        } else {
            try {
                categoryType.valueOf(
                        record.category().toUpperCase(Locale.ROOT)
                );
            } catch (IllegalArgumentException e) {
                errors.add(
                        "Unsupported category type: " + record.category()
                );
            }
        }

        return errors;
    }

    public boolean isValid(TransformedRecord record) {
        return validate(record).isEmpty();
    }

    public void validateOrThrow(TransformedRecord record) {

        List<String> errors = validate(record);

        if (!errors.isEmpty()) {
            throw new IllegalArgumentException(
                    String.join("; ", errors)
            );
        }
    }
}
