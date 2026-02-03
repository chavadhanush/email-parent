package com.ltp.emailproducerservice.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ExcelUploadResponse {
    private boolean success;
    private String message;
    private int totalRowsProcessed;
    private int successfulEmails;
    private int failedEmails;
    private int duplicateEmails;
    private Long uploadRecordId;
    private List<ExcelUploadError> errors;
    private String fileName;
}
