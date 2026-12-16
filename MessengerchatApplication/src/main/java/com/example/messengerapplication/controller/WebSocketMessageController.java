package com.example.messengerapplication.controller;

import com.example.messengerapplication.DTO.MessageResponse;
import com.example.messengerapplication.DTO.WebSocketSendMessageRequest;
import com.example.messengerapplication.service.MessageService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;

@RestController
@Validated
public class WebSocketMessageController {


    private final MessageService messageService;
    private final SimpMessagingTemplate messagingTemplate;

    public WebSocketMessageController(
            MessageService messageService,
            SimpMessagingTemplate messagingTemplate
    ) {
        this.messageService = messageService;
        this.messagingTemplate = messagingTemplate;
    }

    @MessageMapping("/conversations/{conversationId}/send")
    public void sendMessage(
            @DestinationVariable Long conversationId,
            @Valid WebSocketSendMessageRequest request,
            Principal principal
            ) {


        System.out.println("========== WEBSOCKET SEND ==========");
        System.out.println("Conversation ID: " + conversationId);
        System.out.println("Sender: " +
                (principal != null ? principal.getName() : "NULL"));
        System.out.println("Content: " + request.getContent());

        if(principal == null){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Principal is null");
        }

        MessageResponse response = messageService.sendMessage(
                principal.getName(),
                conversationId,
                request.getContent()
        );

        messagingTemplate.convertAndSend(
                "/topic/conversations/" + conversationId,
                response
        );
    }
}
