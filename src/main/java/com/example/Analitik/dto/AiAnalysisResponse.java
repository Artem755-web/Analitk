package com.example.Analitik.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class AiAnalysisResponse {


    @NotNull
    private List<String> analysis;
    private List<FinancialRisk> risks;
}
