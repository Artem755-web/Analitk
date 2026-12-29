package com.example.Analitik.agent.dto;

import jakarta.validation.constraints.NotBlank;

public record AgentRequest(
        @NotBlank(message = "Question cannot be empty")
        String question
) {



}
