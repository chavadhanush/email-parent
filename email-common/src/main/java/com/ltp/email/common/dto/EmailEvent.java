package com.ltp.email.common.dto;

import lombok.Data;

@Data
public class EmailEvent {
    private String campaignId;
    private String to;
    private String subject;
    private String body;
    private boolean html;

}