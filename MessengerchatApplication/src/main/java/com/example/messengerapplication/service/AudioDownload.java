package com.example.messengerapplication.service;

import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;


public record AudioDownload (
        Resource resource,
        String contentType,
        String originalFilename,
        Long fileSizeBytes
){


}
