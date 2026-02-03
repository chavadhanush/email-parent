package com.ltp.emailproducerservice.exception;

import com.ltp.emailproducerservice.dto.ExcelUploadResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(InvalidFileException.class)
    public ResponseEntity<ExcelUploadResponse> handleInvalidFile(InvalidFileException ex) {
        ExcelUploadResponse body = new ExcelUploadResponse();
        body.setSuccess(false);
        body.setMessage(ex.getMessage());
        body.setTotalRowsProcessed(0);
        body.setSuccessfulEmails(0);
        body.setFailedEmails(0);
        body.setDuplicateEmails(0);
        body.setFileName(ex.getFileName());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }

    @ExceptionHandler(ExcelProcessingException.class)
    public ResponseEntity<ExcelUploadResponse> handleExcelProcessing(ExcelProcessingException ex) {
        ExcelUploadResponse body = new ExcelUploadResponse();
        body.setSuccess(false);
        body.setMessage(ex.getMessage());
        body.setTotalRowsProcessed(0);
        body.setSuccessfulEmails(0);
        body.setFailedEmails(0);
        body.setDuplicateEmails(0);
        body.setFileName(ex.getFileName());
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleAny(Exception ex, HttpServletRequest request) {
        HttpStatus status = HttpStatus.INTERNAL_SERVER_ERROR;
        ApiErrorResponse body = new ApiErrorResponse(
                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                ex.getMessage(),
                request != null ? request.getRequestURI() : null
        );
        return ResponseEntity.status(status).body(body);
    }
}

