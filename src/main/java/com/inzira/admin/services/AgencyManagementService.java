package com.inzira.admin.services;

import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.inzira.admin.dtos.AgencyDTO;
import com.inzira.admin.dtos.AgencyUpdateDTO;
import com.inzira.admin.mappers.AgencyMapper;
import com.inzira.agency.entities.Agency;
import com.inzira.agency.repositories.AgencyRepository;
import com.inzira.shared.exceptions.ResourceNotFoundException;
import com.inzira.shared.repositories.UserRepository;
import com.inzira.shared.services.FileStorageService;
import com.inzira.shared.utils.PasswordUtility;

@Service
@Slf4j
public class AgencyManagementService {

    @Autowired
    private AgencyRepository agencyRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private FileStorageService fileStorageService;

    @Autowired
    private PasswordUtility passwordUtility;

    @Autowired
    private AgencyMapper agencyMapper;
    
    // Get all agencies as DTOs
    public List<AgencyDTO> getAllAgencies() {
        return agencyRepository.findAll()
                .stream()
                .map(agencyMapper::toDTO)
                .collect(Collectors.toList());
    }

    // Get agency by ID as DTO with error handling
    public AgencyDTO getAgencyById(UUID id) {
        Agency agency = agencyRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Agency with ID " + id + " not found"));
        return agencyMapper.toDTO(agency);
    }

    // Update agency by ID using DTO + optional MultipartFile
    public AgencyDTO updateAgency(UUID id, AgencyUpdateDTO dto, MultipartFile logoFile) {
        Agency agency = agencyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Agency with ID " + id + " not found"));

        // Store current logo path before updating
        String currentLogoPath = agency.getLogoPath();

        // Update agency fields from DTO
        agencyMapper.updateEntityFromDTO(dto, agency);

        // Handle optional logo - only update if new file is provided
        if (logoFile != null && !logoFile.isEmpty()) {
            handleLogoUpdate(agency, logoFile);
        } else {
            // Keep existing logo if no new file is provided
            agency.setLogoPath(currentLogoPath);
        }

        Agency saved = agencyRepository.save(agency);
        return agencyMapper.toDTO(saved);
    }

    // Reset agency password and return new raw password (handle email sending outside)
    public String resetPassword(UUID agencyId) {
        Agency agency = agencyRepository.findById(agencyId)
                .orElseThrow(() -> new ResourceNotFoundException("Agency not found"));

        String newPassword = passwordUtility.generateInitialPassword(agency.getAgencyName(), agency.getPhoneNumber());
        // agency.setPassword(passwordUtility.encodePassword(newPassword));

        agencyRepository.save(agency);

        // Also update the User entity if it exists
        userRepository.findByEmail(agency.getEmail()).ifPresent(user -> {
            user.setPassword(passwordUtility.encodePassword(newPassword));
            userRepository.save(user);
        });

        return newPassword;
    }

    // Delete agency and delete logo file
    public void deleteAgency(UUID id) {
        Agency agency = agencyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Agency not found"));

        deleteLogoIfExists(agency.getLogoPath());

        // Also delete the User entity if it exists
        userRepository.findByEmail(agency.getEmail()).ifPresent(user -> {
            userRepository.delete(user);
        });

        agencyRepository.deleteById(id);
    }

     // 🔧 Utility: Handle logo replacement
    private void handleLogoUpdate(Agency agency, MultipartFile logoFile) {
        try {
            // Attempt to delete old logo only if it was stored locally
            deleteLogoIfExists(agency.getLogoPath());
            String newLogoPath = fileStorageService.storeFile(logoFile, "user-profile");
            agency.setLogoPath(newLogoPath);
        } catch (IOException e) {
            throw new RuntimeException("Failed to store logo during update", e);
        }
    }

    // 🔧 Utility: Delete logo file if it exists
    private void deleteLogoIfExists(String logoPath) {
        if (logoPath == null || logoPath.isBlank()) return;
        // If it was a remote URL, do not attempt deletion here (no Cloudinary API call yet)
        if (logoPath.startsWith("http://") || logoPath.startsWith("https://")) return;
        // Extract just the filename from the relative path or full URL containing '/uploads/'
        String fileName = logoPath;
        if (logoPath.contains("/uploads/")) {
            fileName = logoPath.substring(logoPath.lastIndexOf("/uploads/") + 9);
        }
        Path fullPath = Paths.get("uploads").resolve(fileName);
        File file = fullPath.toFile();
        if (file.exists()) {
            boolean deleted = file.delete();
            if (deleted) {
                log.debug("Successfully deleted old logo: {}", fileName);
            } else {
                log.warn("Failed to delete old logo: {}", fileName);
            }
        }
    }
}