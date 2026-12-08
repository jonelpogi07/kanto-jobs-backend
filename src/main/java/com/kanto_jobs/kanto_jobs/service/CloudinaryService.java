package com.kanto_jobs.kanto_jobs.service;

import com.cloudinary.Cloudinary;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class CloudinaryService {
    private static final Logger log = LoggerFactory.getLogger(CloudinaryService.class);
    private final Cloudinary cloudinary;

    private static final long MAX_SIZE = 8L * 1024 * 1024;
    private static final Set<String> ALLOWED = Set.of("image/jpeg","image/png","image/webp","image/gif");

    public record UploadResult(String secureUrl, String publicId) {}

    public UploadResult upload(MultipartFile file, String folder) {
        if (file == null || file.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File must not be empty");
        if (file.getSize() > MAX_SIZE) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File too large (max 8 MB)");
        String ct = file.getContentType();
        if (ct == null || !ALLOWED.contains(ct.toLowerCase()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported image type. Please use JPG, PNG, WebP or GIF.");
        try {
            log.info("Cloudinary upload starting folder={} contentType={} sizeBytes={}", folder, ct, file.getSize());
            @SuppressWarnings("unchecked")
            Map<String,Object> res = cloudinary.uploader().upload(file.getBytes(), Map.of(
                "folder", folder,
                "resource_type", "image",
                "allowed_formats", "jpg,png,webp,gif"));
            String secureUrl = (String) res.get("secure_url");
            String publicId = (String) res.get("public_id");
            log.info("Cloudinary upload succeeded publicId={} folder={}", publicId, folder);
            return new UploadResult(secureUrl, publicId);
        } catch (Exception e) {
            log.error("Cloudinary upload failed", e);
            throw new RuntimeException("Upload failed");
        }
    }
}
