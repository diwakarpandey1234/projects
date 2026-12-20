package com.example.messengerapplication.DTO;

import com.example.messengerapplication.model.MessageStatus;
import com.example.messengerapplication.model.MessageType;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

@Setter
@Getter
@AllArgsConstructor
public class MessageResponse {

    private final Long id;
    private final Long conversationId;
    private final Long senderId;
    private final String senderUsername;
    private final String content;
    private final LocalDateTime createdAt;
    private final MessageStatus status;

    private final MessageType messageType;

    private final List<AttachmentResponse> attachments;
}
