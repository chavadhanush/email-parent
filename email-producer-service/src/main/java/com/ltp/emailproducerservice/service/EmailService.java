package com.ltp.emailproducerservice.service;

import com.ltp.emailproducerservice.entity.DispatchStatus;
import com.ltp.emailproducerservice.entity.EmailDispatch;
import com.ltp.emailproducerservice.entity.User;
import com.ltp.emailproducerservice.enums.EmailType;
import com.ltp.emailproducerservice.factory.EmailTemplateRegistry;
import com.ltp.emailproducerservice.factory.EmailTemplateStrategy;
import com.ltp.emailproducerservice.repo.EmailDispatchRepository;
import com.ltp.emailproducerservice.repo.UserRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class EmailService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EmailProducerService producer;

    @Autowired
    private EmailDispatchRepository dispatchRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private EmailTemplateRegistry templateRegistry;

    @Value("${email.batch-size}")
    private int batchSize;

    public void sendPromotionalEmails() {
        sendEmailsByType(EmailType.PROMOTIONAL);
    }

    public void sendOtpEmails(String otpCode) {
        sendEmailsByType(EmailType.OTP, otpCode);
    }

    public void sendRegistrationThanksEmails(String userName) {
        sendEmailsByType(EmailType.REGISTRATION_THANKS, userName);
    }

    private void sendEmailsByType(EmailType emailType, String... params) {

        String campaignId = UUID.randomUUID().toString();

        EmailTemplateStrategy strategy =
                templateRegistry.getStrategy(emailType);

        seedPendingDispatches(campaignId, strategy, params);

        PageRequest pageRequest = PageRequest.of(0, batchSize);

        while (true) {
            List<EmailDispatch> batch = claimPendingBatch(campaignId, pageRequest);
            if (batch.isEmpty()) {
                break;
            }
            batch.forEach(producer::publishEmail);
        }
    }

    private void seedPendingDispatches(
            String campaignId,
            EmailTemplateStrategy strategy,
            String... params) {

        String subject = strategy.subject(params);
        String body = strategy.body(params);
        boolean isHtml = strategy.isHtml();

        List<User> users = userRepository.findByActiveTrue();
        List<EmailDispatch> buffer = new ArrayList<>(batchSize);

        for (User user : users) {

            EmailDispatch dispatch = new EmailDispatch();
            dispatch.setCampaignId(campaignId);
            dispatch.setEmail(user.getEmail());
            dispatch.setSubject(subject);
            dispatch.setBody(body);
            dispatch.setHtml(isHtml);
            dispatch.setStatus(DispatchStatus.PENDING);

            buffer.add(dispatch);

            if (buffer.size() >= batchSize) {
                dispatchRepository.saveAll(buffer);
                buffer.clear();
            }
        }

        if (!buffer.isEmpty()) {
            dispatchRepository.saveAll(buffer);
        }
    }

    protected List<EmailDispatch> claimPendingBatch(
            String campaignId,
            PageRequest pageRequest) {

        List<EmailDispatch> pending = transactionTemplate.execute(status -> {
            List<EmailDispatch> locked =
                    dispatchRepository.lockNextBatch(
                            campaignId,
                            DispatchStatus.PENDING,
                            pageRequest
                    );

            locked.forEach(d -> d.setStatus(DispatchStatus.IN_PROGRESS));
            return dispatchRepository.saveAll(locked);
        });

        return pending == null ? List.of() : pending;
    }
}