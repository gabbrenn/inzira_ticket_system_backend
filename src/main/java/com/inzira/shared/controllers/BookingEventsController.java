package com.inzira.shared.controllers;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.inzira.shared.events.BookingEventsPublisher;
import com.inzira.shared.rate.SseRateLimiter;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

@RestController
@RequestMapping("/api/bookings/events")
// CORS governed globally; endpoint requires JWT auth.
@RequiredArgsConstructor
public class BookingEventsController {

    private final BookingEventsPublisher publisher;
    private final SseRateLimiter sseRateLimiter;

    private String resolveKey(HttpServletRequest request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getName() != null) {
            return "USER:" + auth.getName();
        }
        String ip = request.getHeader("X-Forwarded-For");
        if (ip != null && !ip.isBlank()) {
            int comma = ip.indexOf(',');
            if (comma > -1) ip = ip.substring(0, comma);
            return "IP:" + ip.trim();
        }
        return "IP:" + request.getRemoteAddr();
    }

    @GetMapping(path = "", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Object stream(HttpServletRequest request) {
        String key = resolveKey(request);
        if (!sseRateLimiter.tryAcquire(key)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body("Rate limit exceeded for SSE registrations");
        }
        return publisher.register();
    }
}
