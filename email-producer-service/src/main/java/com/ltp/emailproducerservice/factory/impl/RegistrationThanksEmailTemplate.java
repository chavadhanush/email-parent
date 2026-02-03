package com.ltp.emailproducerservice.factory.impl;

import com.ltp.emailproducerservice.enums.EmailType;
import com.ltp.emailproducerservice.factory.EmailTemplateStrategy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class RegistrationThanksEmailTemplate implements EmailTemplateStrategy {

    @Value("${email.registration.subject:Welcome! Thank You for Registering}")
    private String subject;

    @Override
    public EmailType getType() {
        return EmailType.REGISTRATION_THANKS;
    }

    @Override
    public String subject(String... params) {
        return subject;
    }

    @Override
    public String body(String... params) {
        String userName = params != null && params.length > 0 ? params[0] : "";
        String greeting = (userName != null && !userName.isEmpty()) ? "Hello " + userName + "," : "Hello,";
        return """
            <!doctype html>
            <html>
              <head><meta charset="UTF-8"/><title>Welcome!</title></head>
              <body style="font-family: Arial, sans-serif; padding: 20px; background-color: #f5f5f5">
                <div style="max-width: 600px; margin: 0 auto; background-color: white; padding: 30px; border-radius: 8px;">
                  <h2 style="color: #333;">Thank You for Registering!</h2>
                  <p style="color: #666; font-size: 16px;">%s</p>
                  <p style="color: #666; font-size: 16px;">We're excited to have you on board! Your account has been successfully created.</p>
                  <p style="color: #666; font-size: 16px;">You can now start using all our features and services.</p>
                </div>
              </body>
            </html>
            """.formatted(greeting);
    }

    @Override
    public boolean isHtml() {
        return true;
    }
}
