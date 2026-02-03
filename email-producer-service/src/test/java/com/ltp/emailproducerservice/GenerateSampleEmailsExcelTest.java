package com.ltp.emailproducerservice;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Generates a test Excel file with ~200 rows of emails (valid, duplicates, invalid).
 *
 * Output path:
 * - email-producer-service/target/sample-emails-200.xlsx
 */
class GenerateSampleEmailsExcelTest {

    @Test
    void generate() throws Exception {
        Path out = Path.of("target", "sample-emails-200.xlsx");
        Files.createDirectories(out.getParent());

        try (Workbook wb = new XSSFWorkbook()) {
            Sheet sheet = wb.createSheet("emails");

            // Header
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("email");

            List<String> emails = buildEmails200();

            for (int i = 0; i < emails.size(); i++) {
                Row row = sheet.createRow(i + 1);
                row.createCell(0).setCellValue(emails.get(i));
            }

            sheet.autoSizeColumn(0);

            try (OutputStream os = Files.newOutputStream(out)) {
                wb.write(os);
            }
        }

        System.out.println("Generated: " + out.toAbsolutePath());
    }

    /**
     * 200 rows total:
     * - 180 unique valid emails (user001..user180)
     * - 10 duplicates (repeats of some valid emails)
     * - 10 invalid formats (to trigger validation errors)
     */
    private static List<String> buildEmails200() {
        List<String> result = new ArrayList<>(200);

        // 180 unique valid
        for (int i = 1; i <= 180; i++) {
            result.add(String.format("user%03d@testmail.com", i));
        }

        // 10 duplicates (in-file duplicates)
        result.add("user010@testmail.com");
        result.add("user020@testmail.com");
        result.add("user030@testmail.com");
        result.add("user040@testmail.com");
        result.add("user050@testmail.com");
        result.add("user060@testmail.com");
        result.add("user070@testmail.com");
        result.add("user080@testmail.com");
        result.add("user090@testmail.com");
        result.add("user100@testmail.com");

        // 10 invalid emails (validation errors)
        result.add("not-an-email");
        result.add("missing-at-sign.com");
        result.add("abc@");
        result.add("@domain.com");
        result.add("name@domain");           // missing TLD
        result.add("name@domain..com");      // double dot
        result.add("name domain@test.com");  // space
        result.add("name@.com");             // invalid domain
        result.add("name@domain.c");         // short TLD
        result.add("name@domain,com");       // comma

        // Ensure exactly 200 rows
        if (result.size() != 200) {
            throw new IllegalStateException("Expected 200 emails but got " + result.size());
        }

        return result;
    }
}

