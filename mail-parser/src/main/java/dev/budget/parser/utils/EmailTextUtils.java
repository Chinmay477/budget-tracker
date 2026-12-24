package dev.budget.parser.utils;

import org.jsoup.Jsoup;

public final class EmailTextUtils {

    private EmailTextUtils() {
        throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
    }

    /**
     * Converts HTML to plain text, removing all tags and formatting.
     *
     * @param html the HTML string to convert
     * @return a plain text representation of the HTML
     */
    public static String fromHtml(String html) {

        return Jsoup.parse(html).text();
    }

}
