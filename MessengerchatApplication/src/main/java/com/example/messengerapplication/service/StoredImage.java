package com.example.messengerapplication.service;

public record StoredImage(
        String storageKey,
        String originalFilename,
        String contentType,
        Long fileSizeBytes
) {}
