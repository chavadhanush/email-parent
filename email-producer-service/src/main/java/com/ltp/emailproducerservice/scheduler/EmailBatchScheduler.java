package com.ltp.emailproducerservice.scheduler;

import com.ltp.emailproducerservice.service.EmailService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;



@Component
public class EmailBatchScheduler {

    @Autowired
    private EmailService emailService;

    // Runs every day at 9 AM
    //@Scheduled(cron = "0 0 9 * * ?")
    @Scheduled(fixedRate = 60000)
    public void sendDailyPromotions() {

        System.out.println("Scheduler started email job");
        emailService.sendPromotionalEmails();
    }
}
