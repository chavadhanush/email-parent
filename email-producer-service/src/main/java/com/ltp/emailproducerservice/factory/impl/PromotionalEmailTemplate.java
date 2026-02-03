package com.ltp.emailproducerservice.factory.impl;

import com.ltp.emailproducerservice.enums.EmailType;
import com.ltp.emailproducerservice.factory.EmailTemplateStrategy;
import com.ltp.emailproducerservice.util.EmailTemplateLoader;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class PromotionalEmailTemplate implements EmailTemplateStrategy {

    @Value("${email.promotional.image-url}")
    private String imageUrl;

    @Value("${email.promotional.redirect-url}")
    private String redirectUrl;

    @Value("${email.promotional.subject}")
    private String subject;

    @Override
    public EmailType getType() {
        return EmailType.PROMOTIONAL;
    }

    @Override
    public String subject(String... params) {
        return subject;
    }

    @Override
    public String body(String... params) {
        try {
            String template = EmailTemplateLoader
                    .loadTemplate("templates/disa_whatsapp_email.html");

            return template
                    .replace("{{REDIRECT_URL}}", redirectUrl)
                    .replace("{{IMAGE_URL}}", imageUrl);

        } catch (Exception e) {
            return fallback();
        }
    }

    private String fallback() {
        return """
            <a href="%s">
              <img src="%s" width="600"/>
            </a>
        """.formatted(redirectUrl, imageUrl);
    }

    @Override
    public boolean isHtml() {
        return true;
    }
}