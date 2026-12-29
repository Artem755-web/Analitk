package com.example.Analitik.exception.dto;

import java.time.Instant;

public record ResponseError(

        Instant timestamp,

        int status,

        String error,

        String message,

        String path

) {
}