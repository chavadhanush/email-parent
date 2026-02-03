package com.ltp.emailproducerservice.controller;

import com.ltp.emailproducerservice.dto.ExcelUploadResponse;
import com.ltp.emailproducerservice.service.ExcelUploadService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/excel")
public class ExcelUploadController {

    @Autowired
    private ExcelUploadService excelUploadService;

    /**
     * Upload Excel file containing emails
     * 
     * @param file Excel file (.xlsx or .xls) containing email addresses
     * @return ExcelUploadResponse with processing results
     */
    @PostMapping("/upload")
    public ResponseEntity<ExcelUploadResponse> uploadExcelFile(
            @RequestParam("file") MultipartFile file) {
        ExcelUploadResponse response = excelUploadService.processExcelFile(file);
        return ResponseEntity.status(resolveStatus(response)).body(response);
    }

    private static HttpStatus resolveStatus(ExcelUploadResponse response) {
        if (response == null) {
            return HttpStatus.INTERNAL_SERVER_ERROR;
        }
        if (response.isSuccess()) {
            return HttpStatus.OK;
        }
        if (response.getSuccessfulEmails() == 0 && response.getTotalRowsProcessed() > 0) {
            return HttpStatus.BAD_REQUEST;
        }
        return HttpStatus.PARTIAL_CONTENT;
    }

    /**
     * Health check endpoint for Excel upload service
     */
    @GetMapping("/health")
    public ResponseEntity<String> healthCheck() {
        return ResponseEntity.ok("Excel upload service is running");
    }
}
