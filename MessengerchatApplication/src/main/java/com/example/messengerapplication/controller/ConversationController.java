package com.example.messengerapplication.controller;

import com.example.messengerapplication.DTO.ConversationResponse;
import com.example.messengerapplication.DTO.UnreadCountResponse;
import com.example.messengerapplication.DTO.createConversationRequest;
import com.example.messengerapplication.service.ConversationService;
import com.example.messengerapplication.service.MessageService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/conversations")
public class ConversationController {

    private final ConversationService conversationService;
    private final MessageService messageService;
    private final SimpMessagingTemplate messagingTemplate;

    public ConversationController(ConversationService conversationService,
                                  MessageService messageService,
                                  SimpMessagingTemplate messagingTemplate) {
        this.conversationService = conversationService;
        this.messageService = messageService;
        this.messagingTemplate = messagingTemplate;
    }

    @PostMapping
    public ResponseEntity<ConversationResponse> createConversation(
            Authentication authentication,
            @Valid @RequestBody
            createConversationRequest conversationRequest) {

        ConversationService.CreateResult result = conversationService.createConversation(
                authentication.getName(), conversationRequest.getParticipantUserId()
        );

        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;

        // Tell the other user a conversation was opened with them, so their
        // client can subscribe to its topic and receive messages live.
        if (result.created()) {
            messagingTemplate.convertAndSendToUser(
                    result.conversation().getParticipantUsername(),
                    "/queue/conversations",
                    java.util.Map.of("conversationId", result.conversation().getId())
            );
        }

        return ResponseEntity
                .status(status)
                .body(result.conversation());

    }

    @GetMapping
    public ResponseEntity<Page<ConversationResponse>> getMyConversations(

            Authentication authentication,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        var conversations = conversationService.getMyConversations(
                authentication.getName(),
                page,
                size
        );

        return ResponseEntity.ok(conversations);
    }

    @GetMapping("/{conversationId}/unread-count")
    public ResponseEntity<UnreadCountResponse> getUnreadCount(
            Authentication authentication,
            @PathVariable Long conversationId
    ) {
        UnreadCountResponse response = messageService.getUnreadCount(
                authentication.getName(),
                conversationId
        );

        return ResponseEntity.ok(response);
    }
}


















//import com.example.messengerapplication.DTO.ConversationResponse;
//import com.example.messengerapplication.DTO.UnreadCountResponse;
//import com.example.messengerapplication.DTO.createConversationRequest;
//import com.example.messengerapplication.service.ConversationService;
//import com.example.messengerapplication.service.MessageService;
//import jakarta.validation.Valid;
//import org.springframework.data.domain.Page;



//import org.springframework.http.HttpStatus;
//import org.springframework.http.ResponseEntity;
//import org.springframework.security.core.Authentication;
//import org.springframework.web.bind.annotation.*;
//
//@RestController
//@RequestMapping("/api/v1/conversations")
//public class ConversationController {
//
//    private final ConversationService conversationService;
//    private final MessageService messageService;
//
//    public ConversationController(ConversationService conversationService, MessageService messageService) {
//        this.conversationService = conversationService;
//        this.messageService = messageService;
//    }
//
//    @PostMapping
//    public ResponseEntity<ConversationResponse> createConversation(
//            Authentication authentication,
//            @Valid @RequestBody
//            createConversationRequest conversationRequest) {
//
//        ConversationService.CreateResult result = conversationService.createConversation(
//                authentication.getName(), conversationRequest.getParticipantUserId()
//        );
//
//        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
//
//        return ResponseEntity
//                .status(status)
//                .body(result.conversation());
//
//    }
//
//    @GetMapping
//    public ResponseEntity<Page<ConversationResponse>> getMyConversations(
//
//            Authentication authentication,
//            @RequestParam(defaultValue = "0") int page,
//            @RequestParam(defaultValue = "20") int size
//    ) {
//        var conversations = conversationService.getMyConversations(
//                authentication.getName(),
//                page,
//                size
//        );
//
//        return ResponseEntity.ok(conversations);
//    }
//
//    @GetMapping("/{conversationId}/unread-count")
//    public ResponseEntity<UnreadCountResponse> getUnreadCount(
//            Authentication authentication,
//            @PathVariable Long conversationId
//    ) {
//        UnreadCountResponse response = messageService.getUnreadCount(
//                authentication.getName(),
//                conversationId
//        );
//
//        return ResponseEntity.ok(response);
//    }
//}
