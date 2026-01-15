package com.inzira.shared.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

@ConfigurationProperties(prefix = "app.mail")
@Validated
public class AppMailProperties {
    /** Enable/disable outbound email sending globally. */
    private boolean enabled = false;

    /** Default from address. */
    @NotBlank
    @Email
    private String from = "no-reply@localhost"; // default to allow tests to load context

    /** Subject used when sending ticket to customer. */
    private String ticketSubject = "Your Ticket";

    /** Subject used for password reset emails. */
    private String passwordResetSubject = "Password Reset";

    /** Optional generic subject prefix (e.g. [Inzira]) */
    private String genericSubjectPrefix = "[Inzira]";

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public String getFrom() { return from; }
    public void setFrom(String from) { this.from = from; }

    public String getTicketSubject() { return ticketSubject; }
    public void setTicketSubject(String ticketSubject) { this.ticketSubject = ticketSubject; }

    public String getPasswordResetSubject() { return passwordResetSubject; }
    public void setPasswordResetSubject(String passwordResetSubject) { this.passwordResetSubject = passwordResetSubject; }

    public String getGenericSubjectPrefix() { return genericSubjectPrefix; }
    public void setGenericSubjectPrefix(String genericSubjectPrefix) { this.genericSubjectPrefix = genericSubjectPrefix; }
}
