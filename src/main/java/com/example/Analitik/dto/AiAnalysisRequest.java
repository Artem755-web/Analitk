package com.example.Analitik.dto;

import com.example.Analitik.entity.Type.AnalysisType;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
public class AiAnalysisRequest {

    @NotNull
    private String question;
    @NotNull
    private LocalDate startDate;
    @NotNull
    private LocalDate endDate;
    @NotNull
    private AnalysisType analysisType;
}
