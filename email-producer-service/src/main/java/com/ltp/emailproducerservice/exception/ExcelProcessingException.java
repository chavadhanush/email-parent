package com.ltp.emailproducerservice.exception;

public class ExcelProcessingException extends RuntimeException {
    private final String fileName;

    public ExcelProcessingException(String message, String fileName, Throwable cause) {
        super(message, cause);
        this.fileName = fileName;
    }

    public String getFileName() {
        return fileName;
    }
}

