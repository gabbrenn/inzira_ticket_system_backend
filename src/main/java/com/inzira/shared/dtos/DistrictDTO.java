package com.inzira.shared.dtos;

import java.time.LocalDateTime;

import lombok.Data;

@Data
public class DistrictDTO {
    private Long id;
    private String name;
    private ProvinceDTO province;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
