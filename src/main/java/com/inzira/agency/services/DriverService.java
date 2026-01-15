package com.inzira.agency.services;

import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import com.inzira.agency.entities.Agency;
import com.inzira.agency.repositories.AgencyRepository;
import com.inzira.shared.entities.Driver;
import com.inzira.agency.entities.BranchOffice;
import com.inzira.shared.entities.User;
import com.inzira.shared.exceptions.ResourceNotFoundException;
import com.inzira.shared.repositories.DriverRepository;
import com.inzira.shared.repositories.UserRepository;
import com.inzira.shared.utils.PasswordUtility;

@Service
public class DriverService {

    @Autowired
    private DriverRepository driverRepository;

    @Autowired
    private AgencyRepository agencyRepository;
    @Autowired
    private PasswordUtility passwordUtility;

    @Autowired
    private BCryptPasswordEncoder passwordEncoder;

    @Autowired
    private UserRepository userRepository;

    public Driver createDriver(Driver driver) {
        // Validate agency exists
        Agency agency = agencyRepository.findById(driver.getAgency().getId())
            .orElseThrow(() -> new ResourceNotFoundException("Agency not found"));

        // Check for duplicate email
        if (driverRepository.existsByEmail(driver.getEmail())) {
            throw new IllegalArgumentException("Driver with email " + driver.getEmail() + " already exists");
        }

        // Check for duplicate license number
        if (driverRepository.existsByLicenseNumber(driver.getLicenseNumber())) {
            throw new IllegalArgumentException("Driver with license number " + driver.getLicenseNumber() + " already exists");
        }

        // Generate initial password
        String rawPassword = passwordUtility.generateInitialPassword(driver.getFirstName(), driver.getPhoneNumber());
        driver.setAgency(agency);
        if (driver.getHomeLocation() == null || driver.getHomeLocation().getId() == null) {
            throw new IllegalArgumentException("homeLocation.id is required for driver registration");
        }
        BranchOffice homeRef = new BranchOffice();
        homeRef.setId(driver.getHomeLocation().getId());
        driver.setHomeLocation(homeRef);
        driver.setCurrentLocation(homeRef); // initialize current location to home
        if (driver.getStatus() == null) {
            driver.setStatus("ACTIVE"); // Default status
        }
        Driver savedDriver = driverRepository.save(driver);
        // Optionally, you can send the initial password to the driver via email or other means
        // emailService.sendInitialPassword(driver.getEmail(), rawPassword);

        // Create corresponding User entity for authentication
        User user = new User();
        user.setEmail(driver.getEmail());
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setRole(User.UserRole.DRIVER);
        user.setFirstName(driver.getFirstName());
        user.setLastName(driver.getLastName());
        user.setPhoneNumber(driver.getPhoneNumber());
        user.setStatus("ACTIVE");
        user.setRoleEntityId(savedDriver.getId());
        userRepository.save(user);
            
        return savedDriver;
    }

    public List<Driver> getAllDrivers() {
        return driverRepository.findAll();
    }

    public Driver getDriverById(UUID id) {
        return driverRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Driver not found with ID: " + id));
    }

    public List<Driver> getDriversByAgency(UUID agencyId) {
        return driverRepository.findByAgencyId(agencyId);
    }

    public List<Driver> getActiveDriversByAgency(UUID agencyId) {
        return driverRepository.findByAgencyIdAndStatus(agencyId, "ACTIVE");
    }

    public List<Driver> getActiveDriversAtLocation(Long branchId) {
        return driverRepository.findByCurrentLocationIdAndStatus(branchId, "ACTIVE");
    }

    public Driver updateDriver(UUID id, Driver updatedDriver) {
        Driver existingDriver = driverRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Driver not found with ID: " + id));

        // Check for duplicate email (excluding current driver)
        if (!existingDriver.getEmail().equals(updatedDriver.getEmail()) &&
            driverRepository.existsByEmail(updatedDriver.getEmail())) {
            throw new IllegalArgumentException("Driver with email " + updatedDriver.getEmail() + " already exists");
        }

        // Check for duplicate license number (excluding current driver)
        if (!existingDriver.getLicenseNumber().equals(updatedDriver.getLicenseNumber()) &&
            driverRepository.existsByLicenseNumber(updatedDriver.getLicenseNumber())) {
            throw new IllegalArgumentException("Driver with license number " + updatedDriver.getLicenseNumber() + " already exists");
        }

        String oldEmail = existingDriver.getEmail();

        existingDriver.setFirstName(updatedDriver.getFirstName());
        existingDriver.setLastName(updatedDriver.getLastName());
        existingDriver.setEmail(updatedDriver.getEmail());
        existingDriver.setPhoneNumber(updatedDriver.getPhoneNumber());
        existingDriver.setLicenseNumber(updatedDriver.getLicenseNumber());
        existingDriver.setStatus(updatedDriver.getStatus());

        Driver saved = driverRepository.save(existingDriver);

        // Sync user email if changed
        if (!oldEmail.equals(saved.getEmail())) {
            userRepository.findByEmail(oldEmail).ifPresent(user -> {
                user.setEmail(saved.getEmail());
                userRepository.save(user);
            });
        }
        return saved;
    }

    public String resetPassword(UUID driverId) {
        Driver driver = driverRepository.findById(driverId)
            .orElseThrow(() -> new ResourceNotFoundException("Driver not found"));

        String newPassword = passwordUtility.generateInitialPassword(driver.getFirstName(), driver.getPhoneNumber());
        // driver.setPassword(passwordEncoder.encode(newPassword));

        driverRepository.save(driver);
        return newPassword;
    }

    public void deleteDriver(UUID id) {
        if (!driverRepository.existsById(id)) {
            throw new ResourceNotFoundException("Driver not found with ID: " + id);
        }
        driverRepository.deleteById(id);
    }
}