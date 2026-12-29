package com.example.Analitik.exception;

import org.springframework.http.HttpStatus;

public class TransactionException extends BaseException {

    public TransactionException(String text) {
        super(
               text,
                HttpStatus.NOT_FOUND
        );
    }
}