package com.example.messengerapplication.service;


import org.apache.tika.Tika;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;


@Service
public class DocumentStorageService {

     private static Logger logger = LoggerFactory.getLogger(DocumentStorageService.class);

     private static final long MAX_FILE_SIZE = 10 * 1024 * 1024;

     private static final Set<String> ALLOWED_EXTENSIONS= Set.of(
             "pdf", "doc", "docx", "ppt", "pptx",
             "xls", "xlsx", "txt");

    private static final Map<String, String> ALLOWED_TYPES = Map.ofEntries(
            Map.entry("pdf", "application/pdf"),
            Map.entry("doc", "application/msword"),
            Map.entry("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
            Map.entry("ppt", "application/vnd.ms-powerpoint"),
            Map.entry("pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation"),
            Map.entry("xls", "application/vnd.ms-excel"),
            Map.entry("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
            Map.entry("txt", "text/plain")
    );


    private final Path storageLocation;

    private final Tika tika=new Tika();
    public DocumentStorageService(
            @Value("${app.storage.document-dir}")
            String storageDirectory
    ) {
        this.storageLocation = Paths.get(storageDirectory)
                .toAbsolutePath()
                .normalize();
    }




    public StoredDocument store(MultipartFile file) {

        validateFile(file);

        String originalFilename = sanitizeFilename(
                file.getOriginalFilename()
        );

        String extension = getExtension(originalFilename);

        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unsupported document extension"
            );
        }

        String detectedType;

        try (InputStream inputStream = file.getInputStream()) {
            detectedType = tika.detect(inputStream, originalFilename);
        } catch (IOException exception) {
            logger.error("Could not inspect uploaded document", exception);
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Could not read uploaded document"
            );
        }

        String expectedType = ALLOWED_TYPES.get(extension);

        if (!expectedType.equals(detectedType)) {
            logger.warn(
                    "Document type mismatch. Extension={}, detectedType={}",
                    extension,
                    detectedType
            );

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "File content does not match its extension"
            );
        }

        String storageKey = UUID.randomUUID() + "." + extension;

        Path destination = storageLocation
                .resolve(storageKey)
                .normalize();

        Path temporaryFile = null;

        try {
            temporaryFile = Files.createTempFile(
                    storageLocation,
                    ".document-",
                    ".tmp"
            );
            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(
                        inputStream,
                        temporaryFile,
                        StandardCopyOption.REPLACE_EXISTING
                );
            }

            Files.move(
                    temporaryFile,
                    destination,
                    StandardCopyOption.ATOMIC_MOVE
            );

            temporaryFile = null;

            long storedSize = Files.size(storageLocation);

            logger .info(
                    "Document stored successfully. Key={}, size={} bytes",
                    storageLocation,
                    storedSize
            );

            return new StoredDocument(
                    storageKey,
                    originalFilename,
                    expectedType,
                    storedSize
            );

        } catch (IOException exception) {
            logger.error("Failed to store document", exception);

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Document storage failed",
                    exception
            );

        } finally {
            if (temporaryFile != null) {
                try {
                    Files.deleteIfExists(temporaryFile);
                } catch (IOException exception) {
                    logger.warn(
                            "Could not delete temporary document file: {}",
                            temporaryFile,
                            exception
                    );
                }
            }
        }
    }




    public void delete(String storageKey) {

            Path filePath = resolveSafePath(storageKey);

            try {
                Files.deleteIfExists(filePath);
            } catch (IOException exception) {
                logger.error("Could not delete stored document", exception);
                throw new IllegalStateException(
                        "Could not delete stored document", exception
                );
            }
        }




    public Resource loadAsResource(
            String storageKey
    ) {

        Path filePath = resolveSafePath(storageKey);

        if (!Files.isRegularFile(filePath) || !Files.isReadable(filePath)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Document not found"
            );
        }

        return new FileSystemResource(filePath);
    }





    private Path resolveSafePath(String storageKey) {

        if (storageKey == null ||
                !storageKey.matches("[a-fA-F0-9-]+\\.(pdf|doc|docx|ppt|pptx|xls|xlsx|txt)")) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid document storage key"
            );
        }

        Path filePath = storageLocation.resolve(storageKey).normalize();

        if (!filePath.startsWith(storageLocation)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid document path"
            );
        }

        return filePath;
    }





    private void validateFile(MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Document cannot be empty"
            );
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.PAYLOAD_TOO_LARGE,
                    "Document size cannot exceed 20 MB"
            );
        }
    }





    private @NonNull String getExtension(String filename) {

        int dotIndex = filename.lastIndexOf('.');

        if (dotIndex <= 0 || dotIndex == filename.length() - 1) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Document must have a valid extension"
            );
        }

        return filename.substring(dotIndex + 1)
                .toLowerCase(Locale.ROOT);
    }





    private String sanitizeFilename(String filename) {

        if (filename == null || filename.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Filename is required"
            );
        }

        String sanitized = filename.replace('\\', '/');

        sanitized = sanitized.substring(
                sanitized.lastIndexOf('/') + 1
        );

        sanitized = sanitized.replaceAll("[\\p{Cntrl}]", "_").trim();

        if (sanitized.isBlank() || sanitized.length() > 150) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid filename"
            );
        }

        return sanitized;
    }


}
