package com.example.messengerapplication.DTO;

import ch.qos.logback.core.status.Status;
import com.example.messengerapplication.model.Message;
import com.example.messengerapplication.model.MessageStatus;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@AllArgsConstructor
@Data
public class MessageResponse {

    private final Long id;
    private final Long conversationId;
    private final Long senderId;
    private final String senderUsername;
    private final String content;
    private final LocalDateTime createdAt;
    private final MessageStatus status;

    public MessageResponse(Long id, Long id1, Long id2, String username, String content, LocalDateTime createdAt, MessageStatus status, Long id3, Long conversationId, Long senderId, String senderUsername, String content1, LocalDateTime createdAt1, MessageStatus status1) {
        this.id = id3;
        this.conversationId = conversationId;
        this.senderId = senderId;
        this.senderUsername = senderUsername;
        this.content = content1;
        this.createdAt = createdAt1;
        this.status = status1;
    }

    public LocalDateTime getCreatedAt() {
        return LocalDateTime.now();
    }

}
