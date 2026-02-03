package com.ltp.emailproducerservice.service;

import com.ltp.emailproducerservice.constants.ErrorMessages;
import com.ltp.emailproducerservice.dto.ExcelUploadError;
import com.ltp.emailproducerservice.dto.ExcelUploadResponse;
import com.ltp.emailproducerservice.entity.ExcelUploadRecord;
import com.ltp.emailproducerservice.entity.User;
import com.ltp.emailproducerservice.exception.ExcelProcessingException;
import com.ltp.emailproducerservice.exception.InvalidFileException;
import com.ltp.emailproducerservice.repo.ExcelUploadRecordRepository;
import com.ltp.emailproducerservice.repo.UserRepository;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import java.util.regex.Pattern;

@Service
public class ExcelUploadService {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    );

    private static final long MAX_FILE_SIZE_BYTES = 10L * 1024 * 1024; // 10MB

    private record RowEmail(int rowNumber, String email) {}

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ExcelUploadRecordRepository uploadRecordRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Value("${excel.upload.batch-size:100}")
    private int batchSize;

    @Value("${excel.upload.email-column-index:0}")
    private int defaultEmailColumnIndex;

    @Value("${excel.upload.default-active:true}")
    private boolean defaultActive;

    /**
     * Process Excel file and extract emails
     * Handles errors gracefully - continues processing even if errors occur
     */
    public ExcelUploadResponse processExcelFile(MultipartFile file) {
        String fileName = file != null ? file.getOriginalFilename() : null;

        List<ExcelUploadError> errors = new ArrayList<>();
        int totalRowsProcessed = 0; // number of non-empty email rows we attempted to read
        int successfulEmails = 0;
        int failedEmails = 0;
        int duplicateEmails = 0;

        validateFileOrThrow(file);

        ExcelUploadRecord uploadRecord = new ExcelUploadRecord();
        uploadRecord.setFileName(fileName);
        uploadRecord.setFileSize(file.getSize());
        uploadRecord.setStatus("PROCESSING");
        ExcelUploadRecord savedRecord = uploadRecordRepository.save(uploadRecord);

        try {
            List<RowEmail> rowEmails = extractEmailsFromExcel(file);
            totalRowsProcessed = rowEmails.size();

            Set<String> emailsLower = new HashSet<>(Math.max(16, rowEmails.size()));
            for (RowEmail re : rowEmails) {
                if (re.email() != null) {
                    emailsLower.add(re.email().trim().toLowerCase());
                }
            }

            Set<String> existingEmailsLower = getExistingEmailsLower(new ArrayList<>(emailsLower));
            Set<String> seenInFileLower = new HashSet<>();

            List<RowEmail> toPersist = new ArrayList<>();

            for (RowEmail rowEmail : rowEmails) {
                String raw = rowEmail.email();
                String email = raw == null ? "" : raw.trim();
                String emailLower = email.toLowerCase();

                if (!isValidEmail(email)) {
                    addError(errors, rowEmail.rowNumber(), email, ErrorMessages.INVALID_EMAIL_FORMAT, "VALIDATION_ERROR");
                    failedEmails++;
                    continue;
                }

                if (!seenInFileLower.add(emailLower)) {
                    addError(errors, rowEmail.rowNumber(), email, ErrorMessages.DUPLICATE_EMAIL_IN_FILE, "DUPLICATE");
                    duplicateEmails++;
                    continue;
                }

                if (existingEmailsLower.contains(emailLower)) {
                    addError(errors, rowEmail.rowNumber(), email, ErrorMessages.DUPLICATE_EMAIL_IN_DB, "DUPLICATE");
                    duplicateEmails++;
                    continue;
                }

                toPersist.add(rowEmail);

                if (toPersist.size() >= batchSize) {
                    SaveResult r = saveBatch(toPersist, errors);
                    successfulEmails += r.saved;
                    failedEmails += r.failed;
                    toPersist.clear();
                }
            }

            if (!toPersist.isEmpty()) {
                SaveResult r = saveBatch(toPersist, errors);
                successfulEmails += r.saved;
                failedEmails += r.failed;
            }

            // Update upload record + build response
            String status = successfulEmails > 0
                    ? (failedEmails > 0 ? "PARTIAL_SUCCESS" : "COMPLETED")
                    : "FAILED";

            savedRecord.setTotalRowsProcessed(totalRowsProcessed);
            savedRecord.setSuccessfulEmails(successfulEmails);
            savedRecord.setFailedEmails(failedEmails);
            savedRecord.setDuplicateEmails(duplicateEmails);
            savedRecord.setStatus(status);
            savedRecord.setErrorSummary(generateErrorSummary(errors));
            uploadRecordRepository.save(savedRecord);

            ExcelUploadResponse response = new ExcelUploadResponse();
            response.setSuccess(successfulEmails > 0);
            response.setMessage(buildResponseMessage(successfulEmails, failedEmails, duplicateEmails));
            response.setTotalRowsProcessed(totalRowsProcessed);
            response.setSuccessfulEmails(successfulEmails);
            response.setFailedEmails(failedEmails);
            response.setDuplicateEmails(duplicateEmails);
            response.setUploadRecordId(savedRecord.getId());
            response.setErrors(errors.isEmpty() ? null : errors);
            response.setFileName(fileName);
            return response;
        } catch (InvalidFileException e) {
            // already well-classified for global handler
            throw e;
        } catch (Exception e) {
            // Persist failure bookkeeping, then throw for global handler
            safeMarkUploadFailed(savedRecord, totalRowsProcessed, successfulEmails, failedEmails, duplicateEmails, e);
            throw new ExcelProcessingException(ErrorMessages.FAILED_TO_PROCESS_EXCEL, fileName, e);
        }
    }

    /**
     * Validate uploaded file
     */
    private void validateFileOrThrow(MultipartFile file) {
        String fileName = file != null ? file.getOriginalFilename() : null;

        if (file == null || file.isEmpty()) {
            throw new InvalidFileException(ErrorMessages.FILE_EMPTY_OR_NULL, fileName);
        }

        if (fileName == null || (!fileName.endsWith(".xlsx") && !fileName.endsWith(".xls"))) {
            throw new InvalidFileException(ErrorMessages.INVALID_FILE_FORMAT, fileName);
        }

        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new InvalidFileException(ErrorMessages.FILE_SIZE_EXCEEDED, fileName);
        }
    }

    /**
     * Extract emails from Excel file
     * Tries to find email column automatically or uses default column index
     */
    private List<RowEmail> extractEmailsFromExcel(MultipartFile file) throws IOException {
        List<RowEmail> emails = new ArrayList<>();

        try (InputStream inputStream = file.getInputStream();
             Workbook workbook = createWorkbook(inputStream, file.getOriginalFilename())) {

            Sheet sheet = workbook.getSheetAt(0); // Get first sheet
            if (sheet == null || sheet.getPhysicalNumberOfRows() == 0) {
                throw new InvalidFileException(ErrorMessages.EXCEL_FILE_EMPTY, file.getOriginalFilename());
            }

            // Find email column (look for header or use default index)
            int emailColumnIndex = findEmailColumnIndex(sheet);

            // Process rows (skip header row)
            int firstRowIndex = sheet.getFirstRowNum() + 1;
            int lastRowIndex = sheet.getLastRowNum();

            for (int rowIndex = firstRowIndex; rowIndex <= lastRowIndex; rowIndex++) {
                Row row = sheet.getRow(rowIndex);
                if (row == null) {
                    continue;
                }

                Cell cell = row.getCell(emailColumnIndex);
                if (cell == null) {
                    continue;
                }

                String cellValue = getCellValueAsString(cell);
                if (cellValue != null && !cellValue.trim().isEmpty()) {
                    // rowIndex is 0-based, Excel rows are 1-based
                    emails.add(new RowEmail(rowIndex + 1, cellValue.trim()));
                }
            }
        }

        return emails;
    }

    /**
     * Create appropriate workbook based on file extension
     */
    private Workbook createWorkbook(InputStream inputStream, String fileName) throws IOException {
        if (fileName != null && fileName.endsWith(".xlsx")) {
            return new XSSFWorkbook(inputStream);
        } else {
            return WorkbookFactory.create(inputStream);
        }
    }

    /**
     * Find email column index by looking for header row
     */
    private int findEmailColumnIndex(Sheet sheet) {
        Row headerRow = sheet.getRow(sheet.getFirstRowNum());
        if (headerRow != null) {
            for (int i = 0; i < headerRow.getLastCellNum(); i++) {
                Cell cell = headerRow.getCell(i);
                if (cell != null) {
                    String headerValue = getCellValueAsString(cell);
                    if (headerValue != null) {
                        String headerLower = headerValue.toLowerCase();
                        if (headerLower.contains("email") || headerLower.contains("e-mail")) {
                        return i;
                        }
                    }
                }
            }
        }
        return defaultEmailColumnIndex;
    }

    /**
     * Get cell value as string regardless of cell type
     */
    private String getCellValueAsString(Cell cell) {
        if (cell == null) {
            return null;
        }

        switch (cell.getCellType()) {
            case STRING:
                return cell.getStringCellValue();
            case NUMERIC:
                if (DateUtil.isCellDateFormatted(cell)) {
                    return cell.getDateCellValue().toString();
                } else {
                    // Convert numeric to string without scientific notation
                    double numericValue = cell.getNumericCellValue();
                    if (numericValue == (long) numericValue) {
                        return String.valueOf((long) numericValue);
                    } else {
                        return String.valueOf(numericValue);
                    }
                }
            case BOOLEAN:
                return String.valueOf(cell.getBooleanCellValue());
            case FORMULA:
                try {
                    return cell.getStringCellValue();
                } catch (Exception e) {
                    return String.valueOf(cell.getNumericCellValue());
                }
            default:
                return null;
        }
    }

    /**
     * Get existing emails from database for duplicate checking
     * Uses efficient batch queries to check for existing emails
     */
    private Set<String> getExistingEmailsLower(List<String> emailsLower) {
        if (emailsLower == null || emailsLower.isEmpty()) {
            return Collections.emptySet();
        }

        Set<String> existing = new HashSet<>();

        for (int i = 0; i < emailsLower.size(); i += batchSize) {
            int endIndex = Math.min(i + batchSize, emailsLower.size());
            List<String> batch = emailsLower.subList(i, endIndex);

            try {
                List<User> existingUsers = userRepository.findByEmailInLower(batch);
                for (User u : existingUsers) {
                    if (u.getEmail() != null) {
                        existing.add(u.getEmail().trim().toLowerCase());
                    }
                }
            } catch (RuntimeException e) {
                // If batch query fails, fallback to individual exists checks
                for (String emailLower : batch) {
                    try {
                        if (userRepository.existsByEmailIgnoreCase(emailLower)) {
                            existing.add(emailLower);
                        }
                    } catch (RuntimeException ignored) {
                        // Best-effort; do not fail the upload because of existence check issues.
                    }
                }
            }
        }

        return existing;
    }

    private record SaveResult(int saved, int failed) {}

    private SaveResult saveBatch(List<RowEmail> batch, List<ExcelUploadError> errors) {
        if (batch == null || batch.isEmpty()) {
            return new SaveResult(0, 0);
        }

        List<User> users = new ArrayList<>(batch.size());
        for (RowEmail re : batch) {
            User u = new User();
            u.setEmail(re.email());
            u.setActive(defaultActive);
            users.add(u);
        }

        // Each save batch runs in its own transaction so a failure doesn't poison the whole upload.
        try {
            transactionTemplate.execute(status -> {
                userRepository.saveAll(users);
                return null;
            });
            return new SaveResult(users.size(), 0);
        } catch (RuntimeException batchEx) {
            // If batch save fails, retry per-row to isolate the exact failing email(s)
            int saved = 0;
            int failed = 0;
            for (RowEmail re : batch) {
                try {
                    transactionTemplate.execute(status -> {
                        User u = new User();
                        u.setEmail(re.email());
                        u.setActive(defaultActive);
                        userRepository.save(u);
                        return null;
                    });
                    saved++;
                } catch (RuntimeException rowEx) {
                    failed++;
                    addError(errors, re.rowNumber(), re.email(), ErrorMessages.DATABASE_ERROR + ": " + rowEx.getMessage(), "DATABASE_ERROR");
                }
            }
            return new SaveResult(saved, failed);
        }
    }

    private void addError(List<ExcelUploadError> errors, int rowNumber, String email, String message, String type) {
        errors.add(new ExcelUploadError(rowNumber, email, message, type));
    }

    private void safeMarkUploadFailed(
            ExcelUploadRecord record,
            int totalRowsProcessed,
            int successfulEmails,
            int failedEmails,
            int duplicateEmails,
            Exception e
    ) {
        if (record == null) {
            return;
        }
        try {
            record.setStatus("FAILED");
            record.setErrorSummary(ErrorMessages.FAILED_TO_PROCESS_EXCEL + ": " + e.getMessage());
            record.setTotalRowsProcessed(totalRowsProcessed);
            record.setSuccessfulEmails(successfulEmails);
            record.setFailedEmails(failedEmails);
            record.setDuplicateEmails(duplicateEmails);
            uploadRecordRepository.save(record);
        } catch (RuntimeException ignored) {
            // bookkeeping only - don't mask root error
        }
    }

    /**
     * Validate email format
     */
    private boolean isValidEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            return false;
        }
        return EMAIL_PATTERN.matcher(email.trim()).matches();
    }

    /**
     * Generate error summary
     */
    private String generateErrorSummary(List<ExcelUploadError> errors) {
        if (errors.isEmpty()) {
            return "No errors";
        }

        Map<String, Integer> errorTypeCount = new HashMap<>();
        for (ExcelUploadError error : errors) {
            errorTypeCount.put(error.getErrorType(),
                    errorTypeCount.getOrDefault(error.getErrorType(), 0) + 1);
        }

        StringBuilder summary = new StringBuilder();
        summary.append("Total errors: ").append(errors.size()).append(". ");
        errorTypeCount.forEach((type, count) ->
                summary.append(type).append(": ").append(count).append(". "));

        return summary.toString();
    }

    /**
     * Build response message
     */
    private String buildResponseMessage(int successful, int failed, int duplicates) {
        if (successful == 0 && failed == 0 && duplicates == 0) {
            return ErrorMessages.NO_EMAILS_FOUND;
        }

        StringBuilder message = new StringBuilder();
        message.append("Processed successfully: ").append(successful);
        
        if (failed > 0) {
            message.append(", Failed: ").append(failed);
        }
        
        if (duplicates > 0) {
            message.append(", Duplicates skipped: ").append(duplicates);
        }

        return message.toString();
    }
}
