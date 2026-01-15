package com.inzira.shared.services;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;

@Service
public class FileStorageService {
    @Value("${file.upload-dir}")
    private String uploadDir;

    @Value("${file.storage.provider:local}")
    private String storageProvider; // 'local' or 'cloudinary'

    @Value("${cloudinary.url:}")
    private String cloudinaryUrl;

    private volatile Cloudinary cloudinaryClient;

    // Allow storing in subfolders like "product-images", "user-profile"
    public String storeFile(MultipartFile file, String subfolder) throws IOException {
        String provider = storageProvider == null ? "local" : storageProvider.trim().toLowerCase();
        if ("cloudinary".equals(provider)) {
            return storeToCloudinary(file, subfolder);
        }
        return storeToLocal(file, subfolder);
    }

    private String storeToLocal(MultipartFile file, String subfolder) throws IOException {
        // Generate unique filename
        String fileName = UUID.randomUUID() + "_" + file.getOriginalFilename();

        // Build target path
        Path path = Paths.get(uploadDir, subfolder).toAbsolutePath().normalize();
        Files.createDirectories(path); // Create the subfolder if not exists

        Path filePath = path.resolve(fileName);
        Files.write(filePath, file.getBytes());

        // Return relative path (can be stored in DB)
        return Paths.get(subfolder, fileName).toString().replace("\\", "/");
    }

    @SuppressWarnings("unchecked")
    private String storeToCloudinary(MultipartFile file, String subfolder) throws IOException {
        Cloudinary cloud = getCloudinary();
        String publicId = UUID.randomUUID().toString();
        Map<String, Object> options = new HashMap<>();
        options.put("folder", subfolder != null && !subfolder.isBlank() ? subfolder : "uploads");
        options.put("public_id", publicId);
        options.put("resource_type", "auto"); // auto-detect image/pdf/video

        Map<String, Object> result = cloud.uploader().upload(file.getBytes(), options);
        Object secureUrl = result.get("secure_url");
        if (secureUrl == null) secureUrl = result.get("url");
        if (secureUrl == null) throw new IOException("Cloudinary upload did not return a URL");
        return secureUrl.toString();
    }

    private Cloudinary getCloudinary() {
        if (cloudinaryClient == null) {
            synchronized (this) {
                if (cloudinaryClient == null) {
                    if (cloudinaryUrl != null && !cloudinaryUrl.isBlank()) {
                        cloudinaryClient = new Cloudinary(cloudinaryUrl);
                    } else {
                        // Fallback to env variables CLOUDINARY_URL or individual settings
                        cloudinaryClient = new Cloudinary(ObjectUtils.asMap());
                    }
                }
            }
        }
        return cloudinaryClient;
    }
}
