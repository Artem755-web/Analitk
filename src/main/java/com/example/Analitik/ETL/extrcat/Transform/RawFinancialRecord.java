package com.example.Analitik.ETL.extrcat.Transform;

import com.example.Analitik.entity.Type.CurrencyType;
import com.example.Analitik.entity.Type.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RawFinancialRecord(
        String recordId,
        String date,
        String description,
        String amount,
        String type,
        String currency,
        String category
) {
}
