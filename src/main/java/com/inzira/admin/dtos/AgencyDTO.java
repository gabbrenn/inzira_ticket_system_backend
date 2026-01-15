package com.inzira.admin.dtos;

import java.time.LocalDateTime;
import java.util.UUID;

import lombok.Data;

@Data
public class AgencyDTO {
    private UUID id;
    private String agencyName;
    private String email;
    private String phoneNumber;
    private String address;
    private String status;
    private String logoPath;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
