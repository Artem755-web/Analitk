package com.example.Analitik.dto;

import com.example.Analitik.entity.Type.CurrencyType;
import com.example.Analitik.entity.Type.TransactionType;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class TransactionRequestDto {

    @NotNull
    @Positive
    private BigDecimal amount;

    @NotNull
    private CurrencyType currency;

    @NotNull
    private TransactionType type;

    @NotBlank
    @Size(max = 500)
    private String description;

    @NotNull
    private LocalDate transactionDate;

    @NotNull
    private Long categoryId;

    @NotNull
    private Long companyId;

    @NotNull
    private LocalDate startDate;

    @NotNull
    private LocalDate endDate;
}