package com.example.messengerapplication.DTO;


import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
public class AttachmentResponse {

    private final Long id;
    private final String originalFilename;
    private final String contentType;
    private final Long fileSizeBytes;
    private final Long durationMillis;
    private final String downloadUrl;
}
