package com.example.Analitik.exception;

import org.springframework.http.HttpStatus;

public class UserNotFoundException extends BaseException {

    public UserNotFoundException(Long userId) {
        super(
                "User not found with ID: " + userId,
                HttpStatus.NOT_FOUND
        );
    }

    public UserNotFoundException(String mes) {
        super(
                 mes,
                HttpStatus.NOT_FOUND
        );
    }
}