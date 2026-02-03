package com.ltp.emailconsumerservice.entity;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Table(name = "failed_emails")
@Data
public class FailedEmail {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String email;

    @Column(length = 2000)
    private String reason;
    private int retryCount;
}
