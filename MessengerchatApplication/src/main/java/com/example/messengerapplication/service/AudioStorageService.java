package com.example.messengerapplication.service;


import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;





@Service
public class AudioStorageService {

    private static final long MAX_FILE_SIZE =
            10L * 1024 * 1024;

    private static final Map<String, String> AUDIO_TYPES =
            Map.of(
                    "audio/webm", "webm",
                    "audio/ogg", "ogg",
                    "audio/mp4", "m4a",
                    "audio/mpeg", "mp3",
                    "audio/wav", "wav",
                    "audio/x-wav", "wav",
                    "audio/aac", "aac"
            );

    private final Path storageLocation;

    public AudioStorageService(

            @Value("${app.storage.audio-dir}" )String storageDirectory
    )
     {
        this.storageLocation = Paths.get(storageDirectory).toAbsolutePath().normalize();
    }



    public StoredAudio store(MultipartFile file) {
        validateFile(file);

        String contentType = file.getContentType()
                .split(";")[0]
                .trim()
                .toLowerCase(Locale.ROOT);

        String extension = AUDIO_TYPES.get(contentType);

        String storageFile = UUID.randomUUID() + "." + extension;


        Path destination = storageLocation.resolve(storageFile).normalize();

        if (!destination.startsWith(storageLocation)) {
            throw new IllegalArgumentException(
                    "Invalid storage path"
            );
        }

        try {
            Files.createDirectories(storageLocation);

            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, destination);
            }

            long actualSize = Files.size(destination);

            if (actualSize > MAX_FILE_SIZE) {
                Files.deleteIfExists(destination);

                throw new IllegalArgumentException(
                        "Audio file exceeds 10 MB"
                );
            }

            return new StoredAudio(
                    storageFile,
                    sanitizeFilename(file.getOriginalFilename()),
                    contentType,
                    actualSize
            );
        } catch (IOException exception) {

            throw new RuntimeException(
                    "Could not store audio file",
                    exception
            );
        }

    }

    private void validateFile(MultipartFile file) {
        if(file==null || file.isEmpty()) {
            throw new IllegalArgumentException("Audio file cannot be empty");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException(
                    "Audio file exceeds 10 MB"
            );
        }

        String contentType = file.getContentType();
        if (contentType == null) {
            throw new IllegalArgumentException(
                    "Audio content type is missing"
            );
        }


        int semi = contentType.indexOf(';');
        if (semi >= 0) {
            contentType = contentType.substring(0, semi);
        }
        contentType = contentType.trim().toLowerCase(Locale.ROOT);

        if (!AUDIO_TYPES.containsKey(contentType)) {
            throw new IllegalArgumentException(
                    "Unsupported audio format: " + contentType
            );
        }
    }





    private @NonNull String sanitizeFilename(String filename) {

        if(filename == null) {
            return "voice-message";
        }
        String sanitized = filename.replace('\\', '/');

        sanitized = sanitized.substring(
                sanitized.lastIndexOf('/') + 1
        );

        if (sanitized.length() > 150) {
            sanitized = sanitized.substring(0, 150);
        }

        return sanitized;
    }




    public void delete(String storageKey) {

        if (storageKey == null ||
                !storageKey.matches(
                        "[a-fA-F0-9-]+\\.(webm|ogg|m4a|mp3|wav|aac)"
                )) {

            throw new IllegalArgumentException(
                    "Invalid storage key"
            );
        }
            Path filePath = storageLocation
                    .resolve(storageKey)
                    .normalize();

            if (!filePath.startsWith(storageLocation)) {
                throw new IllegalArgumentException(
                        "Invalid storage path"
                );
            }
            try {
                Files.deleteIfExists(filePath);
            } catch (IOException exception) {
                throw new RuntimeException(
                        "Could not delete audio file",
                        exception
                );
            }
        }





    public Resource loadAsResource(String storageKey) {

        if (storageKey == null ||
                !storageKey.matches(
                        "[a-fA-F0-9-]+\\.(webm|ogg|m4a|mp3|wav|aac)"
                )) {
            throw new IllegalArgumentException("Invalid storage key");
        }

        Path filePath = storageLocation
                .resolve(storageKey)
                .normalize();

        if(!filePath.startsWith(storageLocation)) {
            throw new IllegalArgumentException("Invalid storage path");
        }

        if (!Files.isRegularFile(filePath) ||
                !Files.isReadable(filePath)) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Audio file not found"
            );
        }
        return new FileSystemResource(filePath);

    }





}
