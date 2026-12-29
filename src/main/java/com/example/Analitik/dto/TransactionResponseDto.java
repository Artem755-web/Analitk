package com.example.Analitik.dto;

import com.example.Analitik.entity.Type.CurrencyType;
import com.example.Analitik.entity.Type.TransactionType;
import com.example.Analitik.entity.Type.categoryType;
import jakarta.persistence.Column;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class TransactionResponseDto {

    private Long id;

    @NotNull
    @Positive
    private BigDecimal amount;

    @NotNull
    private CurrencyType currency;

    @NotNull
    private TransactionType type;

    @NotNull
    @Size
    private String description;

    @NotNull
    private LocalDateTime transactionDate;

    @NotNull
    private categoryType category;

    private LocalDateTime createdAt;
}
