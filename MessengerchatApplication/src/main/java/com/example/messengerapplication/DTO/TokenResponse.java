package com.example.messengerapplication.DTO;

import org.springframework.stereotype.Component;


public record TokenResponse(String accessToken, String refreshToken ) {
}
