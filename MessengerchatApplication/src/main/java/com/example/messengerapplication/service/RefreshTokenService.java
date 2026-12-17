package com.example.messengerapplication.service;


import com.example.messengerapplication.DTO.TokenResponse;
import com.example.messengerapplication.model.RefreshToken;
import com.example.messengerapplication.model.User;
import com.example.messengerapplication.repository.RefreshTokenRepository;
import jakarta.transaction.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;

@Service
public class RefreshTokenService {

    private static final long REFRESH_DURATION =
            7L * 24 * 60 * 60;

    private final RefreshTokenRepository refreshTokenRepository;
    private final SecureRandom secureRandom = new SecureRandom();
    private final JwtService jwtService;


    public RefreshTokenService(RefreshTokenRepository refreshTokenRepository, JwtService jwtService) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.jwtService = jwtService;
    }

    @Transactional
    public String  generateRefreshToken(User user) {
        byte[] bytes=new byte[32];
        secureRandom.nextBytes(bytes);

        String rawToken = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);

        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setTokenHash(hash(rawToken));
        refreshToken.setUser(user);
        refreshToken.setExpiryDate(
                Instant.now().plusSeconds(REFRESH_DURATION)
        );
        refreshToken.setRevoked(false);

        refreshTokenRepository.save(refreshToken);

        return rawToken;

    }

    private String hash(String token) {
        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hashed = digest.digest(
                    token.getBytes(StandardCharsets.UTF_8)
            );

            return Base64.getEncoder().encodeToString(hashed);

        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Transactional
    public TokenResponse consume(String rawToken) {

        RefreshToken token = refreshTokenRepository
                .findByTokenHash(hash(rawToken))
                .orElseThrow(() -> unauthorized());

        if (token.isRevoked() ||
                token.getExpiryDate().isBefore(Instant.now())) {
            throw unauthorized();
        }

        token.setRevoked(true);
        String username=token.getUser().getUsername();
        String newAccessToken =
                jwtService.generateToken(username);

        // rotate: the old refresh token is revoked, so hand out a new one
        String newRefreshToken = generateRefreshToken(token.getUser());

        return  new TokenResponse(newAccessToken, newRefreshToken);
    }

    @Transactional
    public void revoke(String rawToken) {
        refreshTokenRepository.findByTokenHash(hash(rawToken))
                .ifPresent(token -> {
                    token.setRevoked(true);
                });

    }

    private ResponseStatusException unauthorized() {
        return new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Invalid or expired refresh token"
        );
    }
}




//package com.example.messengerapplication.service;
//
//
//import com.example.messengerapplication.DTO.TokenResponse;
//import com.example.messengerapplication.model.RefreshToken;
//import com.example.messengerapplication.model.User;
//import com.example.messengerapplication.repository.RefreshTokenRepository;
//import jakarta.transaction.Transactional;
//import org.springframework.http.HttpStatus;
//import org.springframework.stereotype.Service;
//import org.springframework.web.server.ResponseStatusException;
//import java.nio.charset.StandardCharsets;
//import java.security.MessageDigest;
//import java.security.SecureRandom;
//import java.time.Instant;
//import java.util.Base64;
//
//@Service
//public class RefreshTokenService {
//
//    private static final long REFRESH_DURATION =
//            7L * 24 * 60 * 60;
//
//    private final RefreshTokenRepository refreshTokenRepository;
//    private final SecureRandom secureRandom = new SecureRandom();
//    private final JwtService jwtService;
//
//
//    public RefreshTokenService(RefreshTokenRepository refreshTokenRepository, JwtService jwtService) {
//        this.refreshTokenRepository = refreshTokenRepository;
//        this.jwtService = jwtService;
//    }
//
//    @Transactional
//    public String  generateRefreshToken(User user) {
//        byte[] bytes=new byte[32];
//        secureRandom.nextBytes(bytes);
//
//        String rawToken = Base64.getUrlEncoder()
//                .withoutPadding()
//                .encodeToString(bytes);
//
//        RefreshToken refreshToken = new RefreshToken();
//        refreshToken.setTokenHash(hash(rawToken));
//        refreshToken.setUser(user);
//        refreshToken.setExpiryDate(
//                Instant.now().plusSeconds(REFRESH_DURATION)
//        );
//        refreshToken.setRevoked(false);
//
//        refreshTokenRepository.save(refreshToken);
//
//        return rawToken;
//
//    }
//
//    private String hash(String token) {
//        try {
//            MessageDigest digest =
//                    MessageDigest.getInstance("SHA-256");
//
//            byte[] hashed = digest.digest(
//                    token.getBytes(StandardCharsets.UTF_8)
//            );
//
//            return Base64.getEncoder().encodeToString(hashed);
//
//        } catch (Exception e) {
//            throw new IllegalStateException(e);
//        }
//    }
//
//    @Transactional
//    public TokenResponse consume(String rawToken) {
//
//        RefreshToken token = refreshTokenRepository
//                .findByTokenHash(hash(rawToken))
//                .orElseThrow(() -> unauthorized());
//
//        if (token.isRevoked() ||
//                token.getExpiryDate().isBefore(Instant.now())) {
//            throw unauthorized();
//        }
//
//        token.setRevoked(true);
//        String username=token.getUser().getUsername();
//        String newAccessToken =
//                jwtService.generateToken(username);
//
//
//        return  new TokenResponse(newAccessToken, rawToken);
//    }
//
//    @Transactional
//    public void revoke(String rawToken) {
//        refreshTokenRepository.findByTokenHash(hash(rawToken))
//                .ifPresent(token -> {
//                    token.setRevoked(true);
//                });
//
//    }
//
//    private ResponseStatusException unauthorized() {
//        return new ResponseStatusException(
//                HttpStatus.UNAUTHORIZED,
//                "Invalid or expired refresh token"
//        );
//    }
//}
