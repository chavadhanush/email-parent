package com.ltp.emailproducerservice.exception;

public class InvalidFileException extends RuntimeException {
    private final String fileName;

    public InvalidFileException(String message, String fileName) {
        super(message);
        this.fileName = fileName;
    }

    public String getFileName() {
        return fileName;
    }
}

