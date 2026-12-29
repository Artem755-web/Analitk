package com.example.Analitik.ETL.extrcat.Exception;


import com.example.Analitik.ETL.extrcat.Exception.ETLException;

public class DataLoadException extends ETLException {

    public DataLoadException(String message) {
        super(message);
    }

    public DataLoadException(String message, Throwable cause) {
        super(message, cause);
    }
}
