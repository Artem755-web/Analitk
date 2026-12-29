package com.example.Analitik.dto;

import com.example.Analitik.entity.Type.categoryType;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Getter
@Setter
public class FinancialReportResponse {

    @NotNull
    private BigDecimal totalIncome;
    @NotNull
    private BigDecimal totalExpenses;
    @NotNull
    private BigDecimal netProfit;
    @NotNull
    private String currency;
    @NotNull
    private LocalDateTime startDate;
    @NotNull
    private LocalDateTime endDate;
    @NotNull
    private Long transactionCount;
    @NotNull
    private LocalDateTime createdAt;
    @NotNull
    private Map<categoryType, BigDecimal> categoryStatistics;
    @NotNull
    private BigDecimal profitMargin;

    private List<FinancialRisk> risks;

    private String overallAssessment;

}
