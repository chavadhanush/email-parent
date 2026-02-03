package com.ltp.emailproducerservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class EmailProducerServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(EmailProducerServiceApplication.class, args);
    }

}
