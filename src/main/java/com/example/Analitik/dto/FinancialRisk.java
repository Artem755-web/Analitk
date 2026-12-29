package com.example.Analitik.dto;

import lombok.Data;

@Data
public class FinancialRisk {

    private String riskName;

    private String description;

    private String severity;

    private String financialImpact;

    private String recommendation;
}