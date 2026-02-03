package com.ltp.emailproducerservice.service;

import org.springframework.stereotype.Service;

import java.security.SecureRandom;

@Service
public class OTPService {

    private static final SecureRandom RANDOM = new SecureRandom();

    /**
     * Generates a 6-digit secure OTP
     */
    public String generateOtp() {
        int otp = 100000 + RANDOM.nextInt(900000);
        return String.valueOf(otp);
    }
}
