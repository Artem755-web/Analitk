package com.example.Analitik.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(value = HttpStatus.NOT_FOUND)

public class AccessNotException extends RuntimeException {
    public AccessNotException(String message) {
        super(message);
    }
}
