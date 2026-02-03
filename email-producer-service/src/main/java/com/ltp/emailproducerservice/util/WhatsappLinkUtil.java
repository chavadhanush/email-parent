package com.ltp.emailproducerservice.util;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public class WhatsappLinkUtil {

    public static String generate(String phoneNumber, String message) {
        String encodedMsg = URLEncoder.encode(message, StandardCharsets.UTF_8);
        return "https://wa.me/" + phoneNumber + "?text=" + encodedMsg;
    }
}