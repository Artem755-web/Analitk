package com.example.Analitik.kafka.event;

import com.example.Analitik.entity.Type.CurrencyType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionCreatedEvent(
        Long transactionId,
        Long companyId,
        BigDecimal amount,
        CurrencyType currency,
        String type,
        LocalDateTime createdAt
) {
}
