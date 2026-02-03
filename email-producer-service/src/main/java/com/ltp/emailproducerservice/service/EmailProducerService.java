package com.ltp.emailproducerservice.service;


import com.ltp.email.common.dto.EmailEvent;
import com.ltp.emailproducerservice.entity.EmailDispatch;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
public class EmailProducerService {

  @Autowired
    private KafkaTemplate<String, EmailEvent> kafkaTemplate;

    public void publishEmail(EmailDispatch dispatch) {

        EmailEvent event = new EmailEvent();
        event.setCampaignId(dispatch.getCampaignId());
        event.setTo(dispatch.getEmail());
        event.setSubject(dispatch.getSubject());
        event.setBody(dispatch.getBody());
        event.setHtml(dispatch.isHtml());


        kafkaTemplate.send("email-events", dispatch.getCampaignId() + ":" + dispatch.getEmail(), event);
    }
}
