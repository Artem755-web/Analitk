package com.example.Analitik.dto;

import com.example.Analitik.entity.Company;
import com.example.Analitik.entity.Transaction;
import com.example.Analitik.entity.Type.Acceptable;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
public class FinancialReportRequest  {

    private Long id;
    private LocalDateTime createdAt;
    private LocalDateTime updateAt;
    private LocalDateTime endDate;
    private LocalDateTime dateNow;
    private Acceptable acceptable;
    private Company company;
    private LocalDateTime dateTime;
    private Transaction transaction;
    private String period;
    private BigDecimal netProfit;
}
