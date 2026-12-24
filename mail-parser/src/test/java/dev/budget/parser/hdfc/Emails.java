package dev.budget.parser.hdfc;

import dev.budget.parser.utils.EmailTextUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Loads sample HDFC emails from src/test/resources/emails/hdfc as clean text.
 */
final class Emails {

    private Emails() {
    }

    static String text(String file) throws IOException {
        try (InputStream in = Emails.class.getResourceAsStream("/emails/hdfc/" + file)) {
            return EmailTextUtils.fromHtml(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }
}
