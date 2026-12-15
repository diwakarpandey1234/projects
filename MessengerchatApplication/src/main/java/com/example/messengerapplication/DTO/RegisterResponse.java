package com.example.messengerapplication.DTO;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Setter
@Getter
@Data
@AllArgsConstructor
public class RegisterResponse {

    private Long  id;
    private String username;
    private String email;
    private TokenResponse tokenResponse;

}
