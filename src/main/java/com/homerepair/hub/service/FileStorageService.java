package com.homerepair.hub.service;

import com.homerepair.hub.config.UploadProperties;
import com.homerepair.hub.exception.BadRequestException;
import com.homerepair.hub.exception.ResourceNotFoundException;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;

@Service
public class FileStorageService {

    private static final Map<String, String> ALLOWED_TYPES = Map.of(
            "image/jpeg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp"
    );

    private final Path uploadRoot;
    private final long maxBytes;

    public FileStorageService(UploadProperties properties) {
        this.uploadRoot = Path.of(properties.dir()).toAbsolutePath().normalize();
        this.maxBytes = properties.maxBytes();
        try {
            Files.createDirectories(this.uploadRoot);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not initialize upload directory: " + this.uploadRoot, ex);
        }
    }

    public StoredFile storeImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Photo file must not be empty");
        }
        if (file.getSize() > maxBytes) {
            throw new BadRequestException("Photo file exceeds maximum allowed size of " + (maxBytes / (1024 * 1024)) + " MB");
        }

        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_TYPES.containsKey(contentType)) {
            throw new BadRequestException("Only JPEG, PNG, and WebP image uploads are allowed");
        }

        validateMagicBytes(file, contentType);

        String extension = ALLOWED_TYPES.get(contentType);
        String storageKey = UUID.randomUUID() + extension;
        Path target = resolveSafe(storageKey);

        try (InputStream in = file.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to store uploaded photo", ex);
        }

        String sanitizedOriginal = sanitizeFilename(file.getOriginalFilename(), extension);
        return new StoredFile(storageKey, sanitizedOriginal, contentType);
    }

    public Resource loadAsResource(String storageKey) {
        Path filePath = resolveSafe(storageKey);
        if (!Files.exists(filePath) || !Files.isReadable(filePath)) {
            throw new ResourceNotFoundException("Photo file not found");
        }
        try {
            return new UrlResource(filePath.toUri());
        } catch (MalformedURLException ex) {
            throw new ResourceNotFoundException("Photo file could not be read");
        }
    }

    public void deleteQuietly(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        try {
            Path filePath = resolveSafe(storageKey);
            Files.deleteIfExists(filePath);
        } catch (IOException | BadRequestException ignored) {
            // Non-fatal cleanup failure
        }
    }

    private Path resolveSafe(String storageKey) {
        Path resolved = uploadRoot.resolve(storageKey).normalize();
        if (!resolved.startsWith(uploadRoot)) {
            throw new BadRequestException("Invalid file storage key");
        }
        return resolved;
    }

    private void validateMagicBytes(MultipartFile file, String contentType) {
        byte[] header = new byte[12];
        int read;
        try (InputStream in = file.getInputStream()) {
            read = in.read(header);
        } catch (IOException ex) {
            throw new BadRequestException("Could not read uploaded photo");
        }

        boolean valid = switch (contentType) {
            case "image/jpeg" -> read >= 3
                    && (header[0] & 0xFF) == 0xFF
                    && (header[1] & 0xFF) == 0xD8
                    && (header[2] & 0xFF) == 0xFF;
            case "image/png" -> read >= 8
                    && (header[0] & 0xFF) == 0x89
                    && header[1] == 0x50
                    && header[2] == 0x4E
                    && header[3] == 0x47
                    && header[4] == 0x0D
                    && header[5] == 0x0A
                    && header[6] == 0x1A
                    && header[7] == 0x0A;
            case "image/webp" -> read >= 12
                    && header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                    && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P';
            default -> false;
        };

        if (!valid) {
            throw new BadRequestException("Uploaded file content does not match declared image type " + contentType);
        }
    }

    private String sanitizeFilename(String original, String fallbackExt) {
        if (original == null || original.isBlank()) {
            return "repair-photo" + fallbackExt;
        }
        String base = Path.of(original).getFileName().toString()
                .replaceAll("[^a-zA-Z0-9._-]", "_");
        if (base.length() > 120) {
            base = base.substring(base.length() - 120);
        }
        return base.isBlank() ? "repair-photo" + fallbackExt : base;
    }

    public record StoredFile(String storageKey, String originalName, String contentType) {
    }
}
