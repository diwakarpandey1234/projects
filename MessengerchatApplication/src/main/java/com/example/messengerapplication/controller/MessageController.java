package com.example.messengerapplication.controller;

import com.example.messengerapplication.DTO.MessageResponse;
import com.example.messengerapplication.DTO.SendMessageRequest;
import com.example.messengerapplication.service.AudioDownload;
import com.example.messengerapplication.service.DocumentDownload;
import com.example.messengerapplication.service.ImageDownload;
import com.example.messengerapplication.service.MessageService;
import jakarta.validation.Valid;
import org.jspecify.annotations.NonNull;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.http.*;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;






@RestController
@RequestMapping("/api/v1/conversations/{conversationId}/messages")
public class MessageController {

    private final MessageService messageService;
    private final SimpMessagingTemplate messagingTemplate;

    public MessageController(MessageService messageService,
                             SimpMessagingTemplate messagingTemplate) {
        this.messageService = messageService;
        this.messagingTemplate = messagingTemplate;
    }




    // Every change to a message (new / delivered / read) is pushed to the
    // conversation topic so both participants update live.
    private void broadcast(Long conversationId, MessageResponse response) {
        messagingTemplate.convertAndSend(
                "/topic/conversations/" + conversationId,
                response
        );
    }




    @PostMapping
    public ResponseEntity<MessageResponse> sendMessage(
            @NonNull Authentication authentication,
            @PathVariable Long conversationId,
            @Valid @RequestBody SendMessageRequest request) {

        MessageResponse response = messageService.sendMessage(
                authentication.getName(),
                conversationId,
                request
        );

        broadcast(conversationId, response);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }






    @GetMapping
    public ResponseEntity<
            Page<MessageResponse>
            > getConversationMessages(
            @NonNull Authentication authentication,
            @PathVariable Long conversationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        var messages = messageService.getConversationMessages(
                authentication.getName(),
                conversationId,
                page,
                size
        );

        return ResponseEntity.ok(messages);
    }





    @PatchMapping("/{messageId}/read")
    public ResponseEntity<MessageResponse> markMessageAsRead(
            @NonNull Authentication authentication,
            @PathVariable Long conversationId,
            @PathVariable Long messageId) {

        MessageResponse response = messageService.markMessageAsRead(
                authentication.getName(),
                conversationId,
                messageId
        );

        broadcast(conversationId, response);

        return ResponseEntity.ok(response);
    }





    @PatchMapping("/{messageId}/delivered")
    public ResponseEntity<MessageResponse> markAsDelivered(
            @NonNull Authentication authentication,
            @PathVariable Long conversationId,
            @PathVariable Long messageId) {
        MessageResponse response = messageService.markAsDelivered(
                authentication.getName(),
                conversationId,
                messageId
        );

        broadcast(conversationId, response);

        return ResponseEntity.ok(response);
    }




    @PostMapping(
            value = "/voice",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<MessageResponse> sendVoiceMessage(
            @NonNull Authentication authentication,
            @PathVariable Long conversationId,
            @RequestParam("audio") MultipartFile audio,
            @RequestParam("durationMillis") Long durationMillis
    ){

        MessageResponse response = messageService.sendVoiceMessage(
                authentication.getName(),
                conversationId,
                audio,
                durationMillis
        );

        broadcast(conversationId, response);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }




    @GetMapping("/{messageId}/audio")
    public ResponseEntity<Resource> downloadVoiceMessage(

            @NonNull Authentication authentication,

            @PathVariable Long messageId

    ) {

        AudioDownload audio = messageService.getVoiceAudio(
                authentication.getName(),
                messageId
        );

        return ResponseEntity.ok()
                .contentType(
                        MediaType.parseMediaType(audio.contentType())
                )
                .contentLength(audio.fileSizeBytes())
                .header(
                        "Content-Disposition",
                        ContentDisposition.inline()
                                .filename(
                                        audio.originalFilename(),
                                        StandardCharsets.UTF_8
                                )
                                .build()
                                .toString()
                )
                .body(audio.resource());
    }




    @PostMapping(
            value = "/image",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<MessageResponse> sendImageMessage(

            @NonNull Authentication authentication,

            @PathVariable Long conversationId,

            @RequestParam("image") MultipartFile image

    ) throws IOException {

        MessageResponse response =
                messageService.sendImageMessage(
                        authentication.getName(),
                        conversationId,
                        image
                );

        broadcast(conversationId, response);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }





    @GetMapping("/{messageId}/image")
    public ResponseEntity<Resource> downloadImage(

            Authentication authentication,

            @PathVariable Long conversationId,

            @PathVariable Long messageId

    ) throws IOException {

        ImageDownload image = messageService.getImage(
                authentication.getName(),
                conversationId,
                messageId
        );

        return ResponseEntity.ok()
                .contentType(
                        MediaType.parseMediaType(image.contentType())
                )
                .contentLength(image.fileSizeBytes())
                .header(
                        "Content-Disposition",
                        ContentDisposition.inline()
                                .filename(
                                        image.originalFilename(),
                                        StandardCharsets.UTF_8
                                )
                                .build()
                                .toString()
                )
                .header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.noStore())
                .body(image.resource());
    }




    @PostMapping(
            value = "/document",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<MessageResponse> sendDocumentMessage(
            Authentication authentication,
            @PathVariable Long conversationId,
            @RequestParam("document") MultipartFile document
    ) {

        MessageResponse response = messageService.sendDocumentMessage(
                authentication.getName(),
                conversationId,
                document
        );

        // Notify both conversation participants through STOMP
        broadcast(conversationId, response);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }






    @GetMapping("/{messageId}/document")
    public ResponseEntity<Resource> downloadDocument(
            Authentication authentication,
            @PathVariable Long conversationId,
            @PathVariable Long messageId
    ) {

        DocumentDownload document = messageService.getDocument(
                authentication.getName(),
                conversationId,
                messageId
        );

        return ResponseEntity.ok()
                .contentType(
                        MediaType.parseMediaType(document.contentType())
                )
                .contentLength(document.fileSizeBytes())
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(
                                        document.originalFilename(),
                                        StandardCharsets.UTF_8
                                )
                                .build()
                                .toString()
                )
                .header(
                        "X-Content-Type-Options",
                        "nosniff"
                )
                .header(
                        HttpHeaders.CACHE_CONTROL,
                        "no-store"
                )
                .body(document.resource());
    }

}











