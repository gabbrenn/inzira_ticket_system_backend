package com.inzira.shared.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.http.HttpMethod;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.inzira.shared.security.JwtAuthenticationFilter;

import java.util.ArrayList;
import java.util.List;
import java.util.Arrays;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Autowired
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Autowired
    private Environment env;

    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // Public endpoints - allow all
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers("/api/auth/**").permitAll()
                .requestMatchers("/api/guest/**").permitAll()
                .requestMatchers("/api/sse/**").permitAll()
                .requestMatchers("/uploads/**").permitAll()
                .requestMatchers("/api/tickets/verify/**").permitAll()
                .requestMatchers("/api/tickets/download/**").permitAll()
                .requestMatchers("/api/momo/**").permitAll()
                .requestMatchers("/api/payments/**").permitAll()
                .requestMatchers("/api/test/mail/**").permitAll()
                .requestMatchers("/error").permitAll()
                .requestMatchers("/health").permitAll()
                .requestMatchers("/email/send").permitAll()
                // Swagger/OpenAPI endpoints - allow public access to documentation
                .requestMatchers("/swagger-ui/**").permitAll()
                .requestMatchers("/swagger-ui.html").permitAll()
                .requestMatchers("/v3/api-docs/**").permitAll()
                .requestMatchers("/v3/api-docs.yaml").permitAll()
                .requestMatchers("/swagger-resources/**").permitAll()
                .requestMatchers("/webjars/**").permitAll()
                // Temporarily permit agency routes for verification (revert after test)
                .requestMatchers("/api/agency/routes/**").permitAll()
                // Actuator - allow health probes and Prometheus scrape
                .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                .requestMatchers("/actuator/prometheus").permitAll()
                
                // Shared endpoints that multiple roles can access - MUST come before /api/admin/**
                .requestMatchers("/api/admin/districts").permitAll()
                .requestMatchers("/api/admin/districts/**").permitAll()
                .requestMatchers("/api/admin/provinces").permitAll()
                .requestMatchers("/api/admin/provinces/**").permitAll()
                .requestMatchers("/api/admin/routes").hasAnyRole("ADMIN", "AGENCY","AGENT")
                .requestMatchers("/api/admin/routes/**").hasAnyRole("ADMIN", "AGENCY")
                .requestMatchers("/api/agency/schedules/**").permitAll()
                
                // Password change - accessible by all authenticated users
                .requestMatchers("/api/auth/change-password").authenticated()
    
                
                // Admin endpoints
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                
                // Agency endpoints  
                .requestMatchers("/api/agency/**").hasAnyRole("AGENCY", "BRANCH_MANAGER")
                
                // Branch Manager endpoints
                .requestMatchers("/api/branch-manager/**").hasRole("BRANCH_MANAGER")
                
                // Agent endpoints
                .requestMatchers("/api/agent/**").hasRole("AGENT")
                
                // Driver endpoints
                .requestMatchers("/api/driver/**").hasRole("DRIVER")
                
                // Customer endpoints
                .requestMatchers("/api/customers/**").permitAll()
                // Bookings read/create may remain open (adjust as needed) but events stream requires auth
                .requestMatchers("/api/bookings/events").authenticated()
                .requestMatchers("/api/bookings/**").permitAll()
                .requestMatchers("/api/tickets/**").hasAnyRole("CUSTOMER", "ADMIN", "AGENCY", "AGENT")
                
                // All other requests need authentication
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
            .formLogin(form -> form.disable())
            .httpBasic(basic -> basic.disable());

        return http.build();
    }

   @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();

        // Allow all origins
        configuration.addAllowedOriginPattern("*");

        // Allow all HTTP methods
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));

        // Allow all headers
        configuration.addAllowedHeader("*");

        // Allow credentials (cookies, authorization headers)
        configuration.setAllowCredentials(true);

        // Expose additional headers if needed
        configuration.addExposedHeader("Content-Disposition");

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

}