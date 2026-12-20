package com.example.messengerapplication.service;

public record StoredAudio(
        String storageKey,
        String originalFilename,
        String contentType,
        Long fileSizeBytes

) {
}
