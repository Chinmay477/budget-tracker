package dev.budget.api.config;

import dev.budget.parser.EmailParser;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ParserConfig {

    @Bean
    public EmailParser emailParser() {
        return new EmailParser();
    }

}
