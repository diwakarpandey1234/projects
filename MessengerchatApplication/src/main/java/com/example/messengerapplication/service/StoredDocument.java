package com.example.messengerapplication.service;

public record StoredDocument (
        String storageKey,
        String originalFilename,
        String contentType,
        Long fileSizeBytes
){
}
