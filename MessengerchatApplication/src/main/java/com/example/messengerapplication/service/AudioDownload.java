package com.example.messengerapplication.service;

import org.springframework.core.io.Resource;



public record AudioDownload (
        Resource resource,
        String contentType,
        String originalFilename,
        Long fileSizeBytes
){


}
