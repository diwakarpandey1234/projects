package com.example.messengerapplication.DTO;


import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
public class UnreadCountResponse {

    private final Long conversionId;
    private final Long unreadCount;
}
