package com.example.messengerapplication.controller;

import com.example.messengerapplication.DTO.LoginRequestDTO;
import com.example.messengerapplication.DTO.LoginResponseDTO;
import com.example.messengerapplication.DTO.RegisterRequest;
import com.example.messengerapplication.DTO.RegisterResponse;
import com.example.messengerapplication.service.AuthService;
import com.example.messengerapplication.service.JwtService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final JwtService jwtService;

    public AuthController(AuthService authService, JwtService jwtService) {
        this.authService = authService;
        this.jwtService = jwtService;
    }

    @PostMapping("/register")
    public ResponseEntity<RegisterResponse> register(
            @Valid @RequestBody RegisterRequest request) {

        RegisterResponse response = authService.register(request);

        String generateToken=jwtService.generateToken(response.getUsername());
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponseDTO> login(
            @Valid @RequestBody LoginRequestDTO request) {

        return ResponseEntity
                .status(HttpStatus.OK)
                .body(authService.login(request));
    }
}