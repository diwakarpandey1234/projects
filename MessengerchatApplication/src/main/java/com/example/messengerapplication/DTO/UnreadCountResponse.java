package com.example.messengerapplication.DTO;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class UnreadCountResponse {

    private final Long conversationId;
    private final Long unreadCount;
}
