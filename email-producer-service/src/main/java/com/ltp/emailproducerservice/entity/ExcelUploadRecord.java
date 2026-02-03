package com.ltp.emailproducerservice.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.*;
import lombok.Data;

import java.time.Instant;

@Entity
@Table(name = "excel_upload_records")
@Data
public class ExcelUploadRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Column(name = "file_size")
    private Long fileSize;

    @Column(name = "total_rows_processed")
    private int totalRowsProcessed;

    @Column(name = "successful_emails")
    private int successfulEmails;

    @Column(name = "failed_emails")
    private int failedEmails;

    @Column(name = "duplicate_emails")
    private int duplicateEmails;

    @Column(name = "status", nullable = false)
    private String status; // COMPLETED, PARTIAL_SUCCESS, FAILED

    @Column(name = "error_summary", columnDefinition = "TEXT")
    private String errorSummary;

    @Column(name = "uploaded_by")
    private String uploadedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy hh:mm:ss")
    private Instant createdAt;

    @PrePersist
    public void onCreate() {
        this.createdAt = Instant.now();
    }
}
