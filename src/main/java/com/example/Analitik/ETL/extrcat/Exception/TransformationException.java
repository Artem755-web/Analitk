package com.example.Analitik.ETL.extrcat.Exception;

public class TransformationException extends ETLException {

    public TransformationException(String message) {
        super(message);
    }

    public TransformationException(String message, Throwable cause) {
        super(message, cause);
    }
}