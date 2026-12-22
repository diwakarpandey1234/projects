package com.example.messengerapplication.controller;

import com.example.messengerapplication.DTO.MessageResponse;
import com.example.messengerapplication.DTO.TypingEvent;
import com.example.messengerapplication.DTO.WebSocketSendMessageRequest;
import com.example.messengerapplication.service.MessageService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.validation.annotation.Validated;
import org.springframework.stereotype.Controller;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;

@Controller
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




    @MessageMapping("/conversations/{conversationId}/typing")
    public void typing(
            @DestinationVariable Long conversationId,
            @Payload TypingEvent event,
            Principal principal
            ){
        if(principal == null){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Principal is null");
        }

        messageService.validateConversationMember(
                principal.getName(),
                conversationId
        );

        TypingEvent response =new TypingEvent(
                principal.getName(),
                event.typing()
        );

        messagingTemplate.convertAndSend(
                "/topic/conversations/" + conversationId + "/typing",
                response
        );

    }



}

