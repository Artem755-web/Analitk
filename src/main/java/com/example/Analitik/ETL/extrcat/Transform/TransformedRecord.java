package com.example.Analitik.ETL.extrcat.Transform;

import com.example.Analitik.entity.Type.CurrencyType;
import com.example.Analitik.entity.Type.TransactionType;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record TransformedRecord(
        UUID id,
        String recordId,
        LocalDate date,
        String description,
        BigDecimal amount,
        TransactionType type,
        CurrencyType currency,
        String category

) {

}
