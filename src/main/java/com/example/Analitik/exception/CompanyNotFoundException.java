package com.example.Analitik.exception;

import org.springframework.http.HttpStatus;

public class CompanyNotFoundException extends BaseException {

    public CompanyNotFoundException(String message) {
        super(
                  message,
                HttpStatus.NOT_FOUND
        );
    }

}