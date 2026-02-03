package com.ltp.emailproducerservice.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ExcelUploadError {
    private int rowNumber;
    private String email;
    private String errorMessage;
    private String errorType; // VALIDATION_ERROR, DUPLICATE, DATABASE_ERROR, INVALID_FORMAT
}
