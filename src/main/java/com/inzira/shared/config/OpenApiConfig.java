package com.inzira.shared.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import io.swagger.v3.oas.models.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * OpenAPI/Swagger Configuration for Inzira Ticket System
 * 
 * This configuration provides comprehensive API documentation including:
 * - JWT Bearer Authentication scheme
 * - All request/response schemas
 * - Detailed endpoint documentation
 * - Security requirements per endpoint
 * 
 * Access the documentation at:
 * - Swagger UI: http://localhost:8080/swagger-ui.html
 * - OpenAPI JSON: http://localhost:8080/v3/api-docs
 * - OpenAPI YAML: http://localhost:8080/v3/api-docs.yaml
 */
@Configuration
public class OpenApiConfig {

    @Value("${server.port:8080}")
    private String serverPort;

    @Value("${spring.application.name:Inzira Ticket System}")
    private String applicationName;

    @Bean
    public OpenAPI customOpenAPI() {
        // Security scheme for JWT Bearer token
        final String securitySchemeName = "bearerAuth";
        
        return new OpenAPI()
                .info(getApiInfo())
                .servers(getServers())
                .addSecurityItem(new SecurityRequirement().addList(securitySchemeName))
                .components(new Components()
                        .addSecuritySchemes(securitySchemeName, getSecurityScheme()))
                .tags(getTags());
    }

    /**
     * API Information
     */
    private Info getApiInfo() {
        return new Info()
                .title("Inzira Ticket System API")
                .description("""
                        # Inzira Ticket System REST API Documentation
                        
                        Complete API documentation for the Inzira Online Ticket Management System.
                        
                        ## Features
                        - 🎫 **Ticket Booking & Management**: Book, manage, and verify bus tickets
                        - 👥 **Multi-Role Support**: Admin, Agency, Agent, Driver, Customer roles
                        - 🔐 **JWT Authentication**: Secure token-based authentication
                        - 💳 **Payment Integration**: Stripe and MoMo payment gateways
                        - 📧 **Email Notifications**: Automated email confirmations via SendGrid
                        - 📊 **Analytics & Metrics**: Real-time metrics and reporting
                        - 🚌 **Schedule Management**: Bus schedules, routes, and availability
                        - 📱 **QR Code Verification**: Digital ticket verification
                        
                        ## Authentication
                        Most endpoints require JWT authentication. To authenticate:
                        1. Login via `/api/auth/login` with credentials
                        2. Copy the JWT token from the response
                        3. Click 'Authorize' button above
                        4. Enter token in format: `Bearer <your-token>`
                        5. Click 'Authorize' to apply
                        
                        ## Roles & Permissions
                        - **ADMIN**: Full system access - manage agencies, routes, districts
                        - **AGENCY**: Manage buses, drivers, schedules, agents
                        - **BRANCH_MANAGER**: Branch-level operations and metrics
                        - **AGENT**: Create bookings on behalf of customers
                        - **DRIVER**: Verify tickets and access dashboard
                        - **CUSTOMER**: Book tickets, view bookings, manage profile
                        
                        ## Response Format
                        All responses follow a standard format:
                        ```json
                        {
                          "status": "success|error",
                          "message": "Description",
                          "data": { ... }
                        }
                        ```
                        
                        ## Error Codes
                        - **400**: Bad Request - Invalid input
                        - **401**: Unauthorized - Missing or invalid token
                        - **403**: Forbidden - Insufficient permissions
                        - **404**: Not Found - Resource doesn't exist
                        - **409**: Conflict - Duplicate resource
                        - **500**: Internal Server Error
                        
                        ## Rate Limiting
                        API has rate limiting on sensitive endpoints (SSE, password reset).
                        
                        ## Support
                        For issues or questions, contact the development team.
                        """)
                .version("1.0.0")
                .contact(new Contact()
                        .name("Inzira Development Team")
                        .email("support@inzira.com")
                        .url("https://inzira.com"))
                .license(new License()
                        .name("MIT License")
                        .url("https://opensource.org/licenses/MIT"));
    }

    /**
     * Security Scheme - JWT Bearer Authentication
     */
    private SecurityScheme getSecurityScheme() {
        return new SecurityScheme()
                .name("bearerAuth")
                .type(SecurityScheme.Type.HTTP)
                .scheme("bearer")
                .bearerFormat("JWT")
                .description("""
                        JWT Authorization header using the Bearer scheme.
                        
                        Enter your JWT token in the text input below.
                        
                        Example: "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
                        
                        The token will be automatically prefixed with "Bearer " when sent.
                        """);
    }

    /**
     * API Servers
     */
    private List<Server> getServers() {
        return List.of(
                new Server()
                        .url("http://localhost:" + serverPort)
                        .description("Local Development Server"),
                new Server()
                        .url("https://api.inzira.com")
                        .description("Production Server (if applicable)"),
                new Server()
                        .url("https://staging-api.inzira.com")
                        .description("Staging Server (if applicable)")
        );
    }

    /**
     * API Tags - Matching actual controller names with enhanced descriptions
     * Organized in logical order for easy testing
     */
    private List<Tag> getTags() {
        return List.of(
                // 1. AUTHENTICATION - Start here
                new Tag().name("auth-controller").description("🔐 1. AUTHENTICATION - START HERE: Login, register, password management (Get JWT token first!)"),
                new Tag().name("password-controller").description("🔐 1. AUTHENTICATION - Password change and reset"),
                new Tag().name("password-reset-controller").description("🔐 1. AUTHENTICATION - Password reset flow"),
                
                // 2. PUBLIC / GUEST ACCESS - No auth required
                new Tag().name("guest-booking-controller").description("🎫 2. GUEST - Public booking (No authentication needed)"),
                new Tag().name("district-management-controller").description("📍 2. PUBLIC DATA - Districts (No auth)"),
                new Tag().name("province-management-controller").description("📍 2. PUBLIC DATA - Provinces (No auth)"),
                new Tag().name("schedule-controller").description("📅 2. PUBLIC DATA - Browse schedules (No auth)"),
                
                // 3. CUSTOMER FLOW
                new Tag().name("customer-controller").description("👤 3. CUSTOMER - Profile and account management"),
                new Tag().name("booking-controller").description("🎟️ 3. CUSTOMER - Create and manage bookings"),
                new Tag().name("booking-events-controller").description("📡 3. CUSTOMER - Real-time booking events"),
                
                // 4. AGENT
                new Tag().name("agent-profile-controller").description("👔 4. AGENT - Agent profile operations"),
                new Tag().name("agent-booking-controller").description("👥 4. AGENT - Create bookings for customers"),
                
                // 5. DRIVER
                new Tag().name("driver-dashboard-controller").description("🚗 5. DRIVER - Dashboard and statistics"),
                new Tag().name("driver-profile-controller").description("🚗 5. DRIVER - Profile management"),
                new Tag().name("ticket-verification-controller").description("✅ 5. DRIVER - Verify tickets with QR codes"),
                
                // 6. AGENCY MANAGEMENT
                new Tag().name("agency-profile-controller").description("🏢 6. AGENCY - Profile management"),
                new Tag().name("bus-controller").description("🚌 6. AGENCY - Manage bus fleet"),
                new Tag().name("driver-controller").description("🚗 6. AGENCY - Manage drivers"),
                new Tag().name("schedule-controller").description("📅 6. AGENCY - Create and manage schedules"),
                new Tag().name("agency-route-controller").description("🗺️ 6. AGENCY - Route operations"),
                new Tag().name("agent-controller").description("👔 6. AGENCY - Manage agents"),
                new Tag().name("branch-office-controller").description("🏪 6. AGENCY - Manage branch offices"),
                new Tag().name("agency-branch-manager-controller").description("👨‍💼 6. AGENCY - Manage branch managers"),
                new Tag().name("agency-booking-controller").description("📊 6. AGENCY - View all bookings"),
                new Tag().name("agency-metrics-controller").description("📈 6. AGENCY - Performance metrics"),
                
                // 7. BRANCH MANAGER
                new Tag().name("branch-manager-metrics-controller").description("📊 7. BRANCH MANAGER - Branch metrics and reports"),
                
                // 8. ADMIN OPERATIONS
                new Tag().name("admin-controller").description("👑 8. ADMIN - Admin user management"),
                new Tag().name("admin-listing-controller").description("👑 8. ADMIN - List admins and system users"),
                new Tag().name("agency-registration-controller").description("🏢 8. ADMIN - Register new agencies"),
                new Tag().name("agency-management-controller").description("🏢 8. ADMIN - Manage agencies"),
                new Tag().name("route-management-controller").description("🗺️ 8. ADMIN - System-wide route management"),
                new Tag().name("district-management-controller").description("📍 8. ADMIN - District management"),
                new Tag().name("province-management-controller").description("🌍 8. ADMIN - Province management"),
                new Tag().name("schedule-cleanup-controller").description("🧹 8. ADMIN - Schedule cleanup operations"),
                new Tag().name("admin-analytics-controller").description("📊 8. ADMIN - System-wide analytics"),
                new Tag().name("admin-metrics-controller").description("📈 8. ADMIN - System metrics and dashboard"),
                new Tag().name("db-pool-admin-controller").description("💾 8. ADMIN - Database pool management"),
                
                // 9. PAYMENT & SERVICES
                new Tag().name("payment-controller").description("💳 9. PAYMENTS - Payment processing"),
                new Tag().name("stripe-checkout-confirm-controller").description("💳 9. PAYMENTS - Stripe checkout confirmation"),
                new Tag().name("stripe-webhook-controller").description("💳 9. PAYMENTS - Stripe webhooks"),
                new Tag().name("momo-callback-controller").description("📱 9. MOMO - Mobile Money callbacks"),
                new Tag().name("send-email").description("📧 9. EMAIL - Email sending"),
                new Tag().name("test-email-controller").description("📧 9. EMAIL - Test email functionality"),
                new Tag().name("sse-controller").description("📡 9. SSE - Server-Sent Events / Real-time"),
                
                // 10. HEALTH & MONITORING
                new Tag().name("health-controller").description("🏥 10. HEALTH - Health checks and monitoring")
        );
    }
}
