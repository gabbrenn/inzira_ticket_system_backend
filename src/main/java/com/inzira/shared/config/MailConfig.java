package com.inzira.shared.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(AppMailProperties.class)
public class MailConfig {
    // Additional beans (e.g., templating) can be added later
}
