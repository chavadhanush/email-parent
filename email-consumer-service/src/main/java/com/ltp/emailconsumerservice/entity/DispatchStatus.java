package com.ltp.emailconsumerservice.entity;

public enum DispatchStatus {
    PENDING,
    IN_PROGRESS,
    SENT,
    FAILED,
    BOUNCED,
    COMPLAINT,
    INVALID_EMAIL,
    THROTTLED,
    TIMEOUT
}
