package com.ltp.emailproducerservice.constants;

/**
 * Centralized error messages for the application.
 * This ensures consistent error messages across the application and makes them easy to maintain.
 */
public final class ErrorMessages {

    private ErrorMessages() {
        // Utility class - prevent instantiation
    }

    // File Upload Errors
    public static final String FILE_EMPTY_OR_NULL = "File is empty or missing";
    public static final String INVALID_FILE_FORMAT = "Invalid file format. Only .xlsx and .xls files are supported";
    public static final String FILE_SIZE_EXCEEDED = "File size exceeds maximum limit of 10MB";
    public static final String EXCEL_FILE_EMPTY = "Excel file is empty or has no data";
    public static final String FAILED_TO_LOAD_TEMPLATE = "Failed to load email template";
    public static final String FAILED_TO_PROCESS_EXCEL = "Failed to process Excel file";

    // Email Validation Errors
    public static final String INVALID_EMAIL_FORMAT = "Invalid email format";
    public static final String DUPLICATE_EMAIL_IN_FILE = "Duplicate email in Excel file";
    public static final String DUPLICATE_EMAIL_IN_DB = "Email already exists in database";
    public static final String DATABASE_ERROR = "Database error occurred while processing";

    // Processing Errors
    public static final String PROCESSING_ERROR = "Error processing email";
    public static final String NO_EMAILS_FOUND = "No emails found in Excel file";

    // General Errors
    public static final String UNEXPECTED_ERROR = "An unexpected error occurred";
    public static final String VALIDATION_ERROR = "Validation error occurred";
}
