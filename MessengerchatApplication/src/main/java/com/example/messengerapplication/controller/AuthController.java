package com.example.messengerapplication.controller;

import com.example.messengerapplication.DTO.*;
import com.example.messengerapplication.model.User;
import com.example.messengerapplication.repository.RefreshTokenRepository;
import com.example.messengerapplication.repository.UserRepository;
import com.example.messengerapplication.service.AuthService;
import com.example.messengerapplication.service.JwtService;
import com.example.messengerapplication.service.RefreshTokenService;
import jakarta.validation.Valid;
import org.jspecify.annotations.NonNull;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final RefreshTokenService refreshTokenService;
    private final AuthenticationManager authenticationManager;


    public AuthController(AuthService authService,  RefreshTokenService refreshTokenService, AuthenticationManager authenticationManager) {
        this.authService = authService;
        this.refreshTokenService = refreshTokenService;

        this.authenticationManager = authenticationManager;

    }




    @PostMapping("/register")
    public ResponseEntity<RegisterResponse> register(
            @Valid @RequestBody RegisterRequest request) {

        RegisterResponse response = authService.register(request);

        String refreshToken = response.getTokenResponse().refreshToken();

        ResponseCookie cookie =
                createRefreshCookie(refreshToken);

        return ResponseEntity.status(201)
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(response);
    }




    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(
            @CookieValue(
                    name = "refreshToken",
                    required = false
            ) String oldRefreshToken) {

        if (oldRefreshToken == null) {
            return ResponseEntity.status(401).build();
        }

        TokenResponse tokens = refreshTokenService.consume(oldRefreshToken);

        ResponseCookie cookie = createRefreshCookie(tokens.refreshToken());

        // the refresh token only travels in the HttpOnly cookie
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(new TokenResponse(tokens.accessToken(), null));
    }



    private @NonNull ResponseCookie createRefreshCookie(String token) {
        return ResponseCookie.from("refreshToken", token)
                .httpOnly(true)
                .secure(false)
                .sameSite("Lax")
                .path("/api/v1/auth")
                .maxAge(Duration.ofDays(7))
                .build();
    }




    @PostMapping("/login")
    public ResponseEntity<LoginResponseDTO> login(
            @Valid @RequestBody @NonNull LoginRequestDTO request) {

        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getUsername(),
                        request.getPassword()
                )
        );

        LoginResponseDTO loginResponseDTO = authService.login(request);



        ResponseCookie cookie = createRefreshCookie(loginResponseDTO.
                getTokenResponse().
                refreshToken());




        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(loginResponseDTO);
    }




    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(
                    name = "refreshToken",
                    required = false
            ) String refreshToken) {

        if (refreshToken != null) {
            refreshTokenService.revoke(refreshToken);
        }


        ResponseCookie cookie = ResponseCookie
                .from("refreshToken", "")
                .httpOnly(true)
                .secure(false)
                .sameSite("Lax")
                .path("/api/v1/auth")
                .maxAge(Duration.ZERO)
                .build();

        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .build();
    }
}




//package com.example.messengerapplication.controller;
//
//import com.example.messengerapplication.DTO.*;
//import com.example.messengerapplication.model.User;
//import com.example.messengerapplication.repository.RefreshTokenRepository;
//import com.example.messengerapplication.repository.UserRepository;
//import com.example.messengerapplication.service.AuthService;
//import com.example.messengerapplication.service.JwtService;
//import com.example.messengerapplication.service.RefreshTokenService;
//import jakarta.validation.Valid;
//import org.springframework.http.HttpHeaders;
//import org.springframework.http.HttpStatus;
//import org.springframework.http.ResponseCookie;
//import org.springframework.http.ResponseEntity;
//import org.springframework.security.authentication.AuthenticationManager;
//import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
//import org.springframework.web.bind.annotation.*;
//
//import java.time.Duration;
//
//@RestController
//@RequestMapping("/api/v1/auth")
//public class AuthController {
//
//    private final AuthService authService;
//    private final RefreshTokenService refreshTokenService;
//    private final AuthenticationManager authenticationManager;
//
//
//    public AuthController(AuthService authService,  RefreshTokenService refreshTokenService, AuthenticationManager authenticationManager) {
//        this.authService = authService;
//        this.refreshTokenService = refreshTokenService;
//
//        this.authenticationManager = authenticationManager;
//
//    }
//
//    @PostMapping("/register")
//    public ResponseEntity<RegisterResponse> register(
//            @Valid @RequestBody RegisterRequest request) {
//
//        RegisterResponse response = authService.register(request);
//
//        String refreshToken = response.getTokenResponse().refreshToken();
//
//        ResponseCookie cookie =
//                createRefreshCookie(refreshToken);
//
//        return ResponseEntity.status(201)
//                .header(HttpHeaders.SET_COOKIE, cookie.toString())
//                .body(response);
//    }
//
//
//
//
//    @PostMapping("/refresh")
//    public ResponseEntity<TokenResponse> refresh(
//            @CookieValue(
//                    name = "refreshToken",
//                    required = false
//            ) String oldRefreshToken) {
//
//        if (oldRefreshToken == null) {
//            return ResponseEntity.status(401).build();
//        }
//
//        TokenResponse user = refreshTokenService.consume(oldRefreshToken);
//
//       // String newRefreshToken = user.refreshToken();
//
//        //ResponseCookie cookie = createRefreshCookie(newRefreshToken);
//
//        return ResponseEntity.ok()
//
//                .body(user);
//    }
//
//
//
//    private ResponseCookie createRefreshCookie(String token) {
//        return ResponseCookie.from("refreshToken", token)
//                .httpOnly(true)
//                .secure(false)
//                .sameSite("Lax")
//                .path("/api/v1/auth")
//                .maxAge(Duration.ofDays(7))
//                .build();
//    }
//
//    @PostMapping("/login")
//    public ResponseEntity<LoginResponseDTO> login(
//            @Valid @RequestBody LoginRequestDTO request) {
//
//        authenticationManager.authenticate(
//                new UsernamePasswordAuthenticationToken(
//                        request.getUsername(),
//                        request.getPassword()
//                )
//        );
//
//        LoginResponseDTO loginResponseDTO = authService.login(request);
//
//
//
//        ResponseCookie cookie = createRefreshCookie(loginResponseDTO.
//                getTokenResponse().
//                refreshToken());
//
//
//
//
//        return ResponseEntity.ok()
//                .header(HttpHeaders.SET_COOKIE, cookie.toString())
//                .body(loginResponseDTO);
//    }
//
//
//
//
//    @PostMapping("/logout")
//    public ResponseEntity<Void> logout(
//            @CookieValue(
//                    name = "refreshToken",
//                    required = false
//            ) String refreshToken) {
//
//        if (refreshToken != null) {
//            refreshTokenService.revoke(refreshToken);
//        }
//
//
//        ResponseCookie cookie = ResponseCookie
//                .from("refreshToken", "")
//                .httpOnly(true)
//                .secure(false)
//                .sameSite("Lax")
//                .path("/api/v1/auth")
//                .maxAge(Duration.ZERO)
//                .build();
//
//        return ResponseEntity.noContent()
//                .header(HttpHeaders.SET_COOKIE, cookie.toString())
//                .build();
//    }
//}