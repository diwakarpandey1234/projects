package com.example.messengerapplication.controller;

import com.example.messengerapplication.DTO.MessageResponse;
import com.example.messengerapplication.DTO.SendMessageRequest;
import com.example.messengerapplication.service.MessageService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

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
            Authentication authentication,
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
            Authentication authentication,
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
            Authentication authentication,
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
            Authentication authentication,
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

}












//package com.example.messengerapplication.controller;
//
//import com.example.messengerapplication.DTO.MessageResponse;
//import com.example.messengerapplication.DTO.SendMessageRequest;
//import com.example.messengerapplication.service.MessageService;
//import jakarta.validation.Valid;
//import org.springframework.data.domain.Page;
//import org.springframework.http.HttpStatus;
//import org.springframework.http.ResponseEntity;
//import org.springframework.messaging.simp.SimpMessagingTemplate;
//import org.springframework.security.core.Authentication;
//import org.springframework.web.bind.annotation.*;
//
//@RestController
//@RequestMapping("/api/v1/conversations/{conversationId}/messages")
//public class MessageController {
//
//    // MessageController
//    private final MessageService messageService;
//    private final SimpMessagingTemplate messagingTemplate;
//
//    public MessageController(MessageService messageService, SimpMessagingTemplate messagingTemplate) {
//        this.messageService = messageService;
//        this.messagingTemplate = messagingTemplate;
//    }
//
//    @PostMapping
//    public ResponseEntity<MessageResponse> sendMessage(Authentication authentication,
//                                                       @PathVariable Long conversationId, @Valid @RequestBody SendMessageRequest request) {
//
//        MessageResponse response = messageService.sendMessage(authentication.getName(), conversationId, request);
//        messagingTemplate.convertAndSend("/topic/conversations/" + conversationId, response); // add
//        return ResponseEntity.status(HttpStatus.CREATED).body(response);
//    }
//
//
//
//
//    @GetMapping
//    public ResponseEntity<
//            Page<MessageResponse>
//            > getConversationMessages(
//            Authentication authentication,
//            @PathVariable Long conversationId,
//            @RequestParam(defaultValue = "0") int page,
//            @RequestParam(defaultValue = "20") int size) {
//
//        var messages = messageService.getConversationMessages(
//                authentication.getName(),
//                conversationId,
//                page,
//                size
//        );
//
//        return ResponseEntity.ok(messages);
//    }
//
//
//
//    @PatchMapping("/{messageId}/read")
//    public ResponseEntity<MessageResponse> markMessageAsRead(
//            Authentication authentication,
//            @PathVariable Long conversationId,
//            @PathVariable Long messageId) {
//
//        MessageResponse response = messageService.markMessageAsRead(
//                authentication.getName(),
//                conversationId,
//                messageId
//        );
//
//        return ResponseEntity.ok(response);
//    }
//
//
//    @PatchMapping("/{messageId}/delivered")
//    public void markAsDelivered(
//            Authentication authentication,
//            @PathVariable Long conversationId,
//            @PathVariable Long messageId) {
//        messageService.markAsDelivered(
//                authentication.getName(),
//                conversationId,
//                messageId
//        );
//    }
//
//}
