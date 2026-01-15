package com.inzira.driver.dtos;

import java.util.UUID;
import lombok.Data;

@Data
public class TicketVerificationRequest {
    private UUID driverId;
    private String bookingReference;
    private String qrData;
}