package com.example.messengerapplication.service;


import jakarta.validation.constraints.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.*;
import java.util.Iterator;
import java.util.UUID;






@Service
public class ImageStorageService {

    private static final Logger log =
            LoggerFactory.getLogger(ImageStorageService.class);

    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024;
    private static final long MAX_PIXELS = 20000000L;

    private final Path storageLocation;


    public ImageStorageService(
            @Value("${app.storage.image-dir}")
            String storageDirectory) {
        this.storageLocation = Paths.
                get(storageDirectory).
                toAbsolutePath()
                .normalize();
    }




    public StoredImage store(MultipartFile file) throws IOException {

        log.info("file validation called");
        validateFile(file);
        log.info("file validation completed");

        Path temporaryFile = null;
        try {
            Files.createDirectories(storageLocation);
            byte[] imageBytes = file.getBytes();

            ImageReader reader = getImageReader(imageBytes);

            String format;
            BufferedImage image;

            try (ImageInputStream input = ImageIO.createImageInputStream(
                    new ByteArrayInputStream(imageBytes)
            )) {
                reader.setInput(input, true, true);

                format = reader.getFormatName().toLowerCase();

                if (!format.equals("jpeg") && !format.equals("png")) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid image format");
                }
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);

                if (width <= 0 || height <= 0 ||
                        (long) width * height > MAX_PIXELS) {

                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Image dimensions are not compatible"
                    );
                }

                    image = reader.read(0);
                    if (image == null) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image is empty");
                    }



                }finally {
                reader.dispose();
            }

                String extension = format.equals("jpeg") ? "jpg" : "png";
                String contentType = format.equals("jpeg")
                        ? "image/jpeg"
                        : "image/png";

                String storageKey = UUID.randomUUID() + "." + extension;

                Path destination = storageLocation
                        .resolve(storageKey)
                        .normalize();

                if (!destination.startsWith(storageLocation)) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Invalid storage path"
                    );
                }


                // Create temporary file inside the same directory.
                temporaryFile = Files.createTempFile(
                        storageLocation,
                        ".upload-",
                        ".tmp"
                );

                boolean written = ImageIO.write(
                        image,
                        format,
                        temporaryFile.toFile()
                );

                if (!written) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Could not process image"
                    );
                }

                try {
                    Files.move(
                            temporaryFile,
                            destination,
                            StandardCopyOption.ATOMIC_MOVE
                    );
                } catch (AtomicMoveNotSupportedException exception) {
                    Files.move(temporaryFile, destination);
                }

                temporaryFile = null;

                String originalFilename =
                        santizeFilename(file.getOriginalFilename());


                return new StoredImage(
                        storageKey,
                        originalFilename,
                        contentType,
                        Files.size(destination)
                );

            } catch (ResponseStatusException exception) {
                throw exception;

            } catch (IOException exception) {
                throw new ResponseStatusException(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "Image storage failed",
                        exception
                );
            } finally {

                if (temporaryFile != null) {
                    try {
                        Files.deleteIfExists(temporaryFile);
                    } catch (IOException ex) {

                    }
                }
            }
        }




    private void validateFile(MultipartFile file) {

        if (file == null ||
                file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Image cannot be empty");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.PAYLOAD_TOO_LARGE,
                    "image size must not exceed 10MB"
            );
        }
    }




    private ImageReader getImageReader(byte[] imageBytes) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(imageBytes))) {

            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);

            if (!readers.hasNext()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Uploaded file is not a support image");
            }
            return readers.next();
        }
    }




    private @NotNull String santizeFilename(String filename) {

        if (filename == null || filename.isEmpty()) {
            return "image";
        }

        String sanitized = filename.replace('\\', '/');

        sanitized = sanitized.substring(
                sanitized.lastIndexOf('/') + 1
        );

        sanitized = sanitized.replaceAll(
                "[^a-zA-Z0-9._-]",
                "_"
        );

        if (sanitized.length() > 150) {
            sanitized = sanitized.substring(0, 150);
        }

        return sanitized.isBlank() ? "image" : sanitized;

    }




    public Resource loadFileAsResource(String storageKey) throws IOException {

        if (storageKey == null || !storageKey.matches(
                "[a-fA-F0-9-]+\\.(jpg|png)"
        )) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid image storage key");
        }

        Path filePath = storageLocation.
                resolve(storageKey).
                normalize();

        if (!filePath.startsWith(storageLocation)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid image storage path"
            );
        }
        if (!Files.isRegularFile(filePath) ||
                !Files.isReadable(filePath)) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Image not found"
            );
        }
        return new FileSystemResource(filePath);
    }




    public void delete(String storageKey) throws IOException {

        if (storageKey == null || !storageKey.matches(
                "[a-fA-F0-9-]+\\.(jpg|png)"
        )) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid image storage key");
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
            throw new IllegalStateException(
                    "Could not delete image",
                    exception
            );
        }

    }



}