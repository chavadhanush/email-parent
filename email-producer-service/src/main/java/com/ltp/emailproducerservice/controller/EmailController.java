package com.ltp.emailproducerservice.controller;

import com.ltp.emailproducerservice.service.EmailService;
import com.ltp.emailproducerservice.service.OTPService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/emails")
public class EmailController {

    @Autowired
    private EmailService emailService;

       @Autowired
        private OTPService otpService;

    /**
     * Send promotional emails (uses strategy pattern)
     */
    @PostMapping("/send-promotions")
    public ResponseEntity<String> sendPromotionalEmails() {
        emailService.sendPromotionalEmails();
        return ResponseEntity.ok("Promotional emails sending started");
    }

    /**
     * Send OTP emails (uses strategy pattern)
     * @param otpCode The OTP code to send
     */
@PostMapping("/send-otp")
public ResponseEntity<String> sendOtp() {

    String otp = otpService.generateOtp();

    emailService.sendOtpEmails(otp);

    return ResponseEntity.ok("OTP sent successfully");
}

    /**
     * Send registration thanks emails (uses strategy pattern)
     * @param userName Optional user name for personalization
     */
    @PostMapping("/send-registration-thanks")
    public ResponseEntity<String> sendRegistrationThanksEmails(
            @RequestParam(required = false) String userName) {
        emailService.sendRegistrationThanksEmails(userName);
        return ResponseEntity.ok("Registration thanks emails sending started");
    }
}
