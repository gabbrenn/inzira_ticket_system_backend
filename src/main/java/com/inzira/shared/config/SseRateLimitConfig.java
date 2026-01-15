package com.inzira.shared.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.inzira.shared.rate.SseRateLimiter;

@Configuration
public class SseRateLimitConfig {

    @Bean
    public SseRateLimiter sseRateLimiter() {
        // limit 10 registrations per minute per key
        return new SseRateLimiter(10, 60_000L);
    }
}
