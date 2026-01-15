package com.inzira.agency.dtos;

import java.util.UUID;

import lombok.Data;

@Data
public class AgencyDTO {
    private UUID id;
    private String agencyName;
}
