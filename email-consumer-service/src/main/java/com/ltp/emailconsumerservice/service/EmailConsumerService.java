package com.ltp.emailconsumerservice.service;

import com.ltp.email.common.dto.EmailEvent;
import com.ltp.emailconsumerservice.entity.DispatchStatus;
import com.ltp.emailconsumerservice.entity.EmailDispatch;
import com.ltp.emailconsumerservice.entity.FailedEmail;
import com.ltp.emailconsumerservice.repo.EmailDispatchRepository;
import com.ltp.emailconsumerservice.repo.FailedEmailRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import software.amazon.awssdk.awscore.exception.AwsServiceException;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.exception.SdkServiceException;
import software.amazon.awssdk.services.ses.SesClient;
import software.amazon.awssdk.services.ses.model.*;

import java.net.SocketTimeoutException;

@Service
public class EmailConsumerService {

    private static final int FAILED_REASON_MAX_LENGTH = 2000;

    private enum ErrorCategory {
        THROTTLED,
        TIMEOUT,
        SERVER_ERROR,
        INVALID_EMAIL,
        BOUNCE,
        SPAM,
        OTHER
    }

    @Autowired
    private SesClient sesClient;

    @Autowired
    private FailedEmailRepository failedRepo;

    @Autowired
    private EmailDispatchRepository dispatchRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Value("${aws.ses.source-email:verified@yourdomain.com}")
    private String sourceEmail;

    @Value("${email.consumer.max-retries:3}")
    private int maxRetries;

    @Value("${email.consumer.backoff-ms:500}")
    private long backoffMs;

    private long windowStartMs = System.currentTimeMillis();
    private int sentInWindow = 0;

    @KafkaListener(
            topics = "email-events",
            groupId = "email-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void consume(EmailEvent event) {

        EmailDispatch dispatch = lockAndMarkInProgress(event);

        if (dispatch.getStatus() == DispatchStatus.SENT) {
            return;
        }

        sendWithRetry(dispatch, event);
    }

    private EmailDispatch lockAndMarkInProgress(EmailEvent event) {
        return transactionTemplate.execute(status -> {
            EmailDispatch dispatch = dispatchRepository
                    .lockByCampaignAndEmail(event.getCampaignId(), event.getTo())
                    .orElseGet(() -> createDispatch(event));

            if (dispatch.getStatus() != DispatchStatus.SENT) {
                dispatch.setStatus(DispatchStatus.IN_PROGRESS);
                dispatch.setLastErrorCategory(null);
                dispatch.setLastErrorMessage(null);
                dispatchRepository.save(dispatch);
            }

            return dispatch;
        });
    }

    private EmailDispatch createDispatch(EmailEvent event) {
        EmailDispatch d = new EmailDispatch();
        d.setCampaignId(event.getCampaignId());
        d.setEmail(event.getTo());
        d.setSubject(event.getSubject());
        d.setBody(event.getBody());
        d.setHtml(event.isHtml());
        d.setStatus(DispatchStatus.PENDING);
        d.setRetryCount(0);
        return dispatchRepository.save(d);
    }

    private void sendWithRetry(EmailDispatch dispatch, EmailEvent event) {
        int attempt = 0;

        while (attempt < maxRetries) {
            try {
                throttle();
                sendWithSes(event);

                updateDispatch(dispatch, DispatchStatus.SENT, null, null, attempt);
                return;
            } catch (Exception ex) {
                attempt++;
                ErrorCategory category = classify(ex);

                if (shouldRetry(category) && attempt < maxRetries) {
                    updateDispatch(dispatch, DispatchStatus.IN_PROGRESS,
                            category.name(), ex.getMessage(), attempt);
                    sleepQuietly(backoffMs * attempt);
                    continue;
                }

                DispatchStatus status = mapToStatus(category);
                updateDispatch(dispatch, status, category.name(), ex.getMessage(), attempt);
                persistFailure(event, attempt, category, ex);
                return;
            }
        }
    }

    private void sendWithSes(EmailEvent event) {

        Content subject = Content.builder()
                .charset("UTF-8")
                .data(event.getSubject())
                .build();

        Body body;
        if (event.isHtml()) {
            body = Body.builder()
                    .html(h -> h.charset("UTF-8").data(event.getBody()))
                    .build();
        } else {
            body = Body.builder()
                    .text(t -> t.charset("UTF-8").data(event.getBody()))
                    .build();
        }

        SendEmailRequest request = SendEmailRequest.builder()
                .source(sourceEmail)
                .destination(d -> d.toAddresses(event.getTo()))
                .message(m -> m.subject(subject).body(body))
                .build();

        sesClient.sendEmail(request);
    }

    private synchronized void throttle() throws InterruptedException {
        long now = System.currentTimeMillis();
        if (now - windowStartMs >= 1000) {
            windowStartMs = now;
            sentInWindow = 0;
        }
        sentInWindow++;
    }

    private ErrorCategory classify(Exception ex) {
        if (ex instanceof InterruptedException) {
            Thread.currentThread().interrupt();
            return ErrorCategory.TIMEOUT;
        }
        if (ex instanceof SesException) {
            return ErrorCategory.SERVER_ERROR;
        }
        if (ex instanceof AwsServiceException || ex instanceof SdkServiceException) {
            return ErrorCategory.SERVER_ERROR;
        }
        if (ex instanceof SdkClientException client &&
                client.getCause() instanceof SocketTimeoutException) {
            return ErrorCategory.TIMEOUT;
        }
        return ErrorCategory.OTHER;
    }

    private boolean shouldRetry(ErrorCategory category) {
        return category == ErrorCategory.THROTTLED
                || category == ErrorCategory.TIMEOUT
                || category == ErrorCategory.SERVER_ERROR;
    }

    private DispatchStatus mapToStatus(ErrorCategory category) {
        return switch (category) {
            case TIMEOUT -> DispatchStatus.TIMEOUT;
            case BOUNCE -> DispatchStatus.BOUNCED;
            case SPAM -> DispatchStatus.COMPLAINT;
            case INVALID_EMAIL -> DispatchStatus.INVALID_EMAIL;
            default -> DispatchStatus.FAILED;
        };
    }

    private void persistFailure(EmailEvent event, int attempts,
                                ErrorCategory category, Exception ex) {

        String msg = category.name() + ": " + ex.getMessage();
        if (msg.length() > FAILED_REASON_MAX_LENGTH) {
            msg = msg.substring(0, FAILED_REASON_MAX_LENGTH);
        }

        FailedEmail failed = new FailedEmail();
        failed.setEmail(event.getTo());
        failed.setReason(msg);
        failed.setRetryCount(attempts);
        failedRepo.save(failed);
    }

    private void updateDispatch(EmailDispatch dispatch, DispatchStatus status,
                                String category, String message, int attempts) {

        transactionTemplate.execute(tx -> {
            dispatch.setStatus(status);
            dispatch.setRetryCount(attempts);
            dispatch.setLastErrorCategory(category);
            dispatch.setLastErrorMessage(message);
            dispatchRepository.save(dispatch);
            return null;
        });
    }

    private void sleepQuietly(long delayMs) {
        try {
            Thread.sleep(delayMs);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }
}