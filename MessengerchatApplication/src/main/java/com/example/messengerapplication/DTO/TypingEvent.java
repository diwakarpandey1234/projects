package com.example.messengerapplication.DTO;

public record TypingEvent(
        String username,
        boolean typing
) {};
