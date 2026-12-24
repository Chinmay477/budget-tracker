package dev.budget.parser;

import dev.budget.parser.utils.EmailTextUtils;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

public class EmailTextUtilsTest {

    @Test
    void turnsHtmlIntoOneCleanLine() {
        String html = "<p>Rs.290.00&nbsp;is   debited</p><p>from your <b>account</b></p>";

        assertThat(EmailTextUtils.fromHtml(html))
                .isEqualTo("Rs.290.00 is debited from your account");
    }
}
