package com.ltp.emailproducerservice.factory.impl;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.ltp.emailproducerservice.enums.EmailType;
import com.ltp.emailproducerservice.factory.EmailTemplateStrategy;

@Component
public class OtpEmailTemplate implements EmailTemplateStrategy {

    @Value("${email.otp.subject}")
    private String subject;

    @Override
    public EmailType getType() {
        return EmailType.OTP;
    }

    @Override
    public String subject(String... params) {
        return subject;
    }

    @Override
    public String body(String... params) {
        return "<h1>Your OTP: " + params[0] + "</h1>";
    }

    @Override
    public boolean isHtml() {
        return true;
    }
}