package com.ltp.emailproducerservice.factory;

import com.ltp.emailproducerservice.enums.EmailType;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
public class EmailTemplateRegistry {

    private final Map<EmailType, EmailTemplateStrategy> strategies;

    public EmailTemplateRegistry(List<EmailTemplateStrategy> strategyList) {
        this.strategies = strategyList.stream()
                .collect(Collectors.toMap(
                        EmailTemplateStrategy::getType,
                        s -> s
                ));
    }

    public EmailTemplateStrategy getStrategy(EmailType type) {
        EmailTemplateStrategy strategy = strategies.get(type);
        if (strategy == null) {
            throw new IllegalArgumentException("No email template found for " + type);
        }
        return strategy;
    }
}