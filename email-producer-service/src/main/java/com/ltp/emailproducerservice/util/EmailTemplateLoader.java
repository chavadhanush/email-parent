package com.ltp.emailproducerservice.util;

import com.ltp.emailproducerservice.constants.ErrorMessages;
import org.springframework.core.io.ClassPathResource;

import java.nio.file.Files;

public class EmailTemplateLoader {

    public static String loadTemplate(String path) {
        try {
            return new String(
                Files.readAllBytes(new ClassPathResource(path).getFile().toPath())
            );
        } catch (Exception e) {
            throw new RuntimeException(ErrorMessages.FAILED_TO_LOAD_TEMPLATE + ": " + path, e);
        }
    }
}