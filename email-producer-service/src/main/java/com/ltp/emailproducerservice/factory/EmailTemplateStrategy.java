package com.ltp.emailproducerservice.factory;

import com.ltp.emailproducerservice.enums.EmailType;

public interface EmailTemplateStrategy {

    EmailType getType();

    String subject(String... params);

    String body(String... params);

    boolean isHtml();
}
