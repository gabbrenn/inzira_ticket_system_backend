package com.inzira.shared.exceptions;

// Custom exception for not found resources
public class ResourceNotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L; // Added to satisfy Serialization warning with -Xlint:all

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
