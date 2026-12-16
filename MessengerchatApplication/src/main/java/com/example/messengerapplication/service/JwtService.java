package com.example.messengerapplication.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

@Service
public class JwtService {

    private static final long EXPIRATION_TIME =
            60*60*24*1000*7L; // 1 week

    private final String SECRET_KEY =
            "THIS_IS_MY_SUPER_SECRET_KEY_1234567890!@#$%^&*()";

    private final SecretKey key = Keys.hmacShaKeyFor(
            SECRET_KEY.getBytes(StandardCharsets.UTF_8)
    );


    @Transactional
    public String generateToken(String username) {

            return Jwts.builder()
                    .subject(username)
                    .issuedAt(new Date())
                    .expiration(
                            new Date(System.currentTimeMillis()
                                    + EXPIRATION_TIME)
                    )
                    .signWith(key, Jwts.SIG.HS256)
                    .compact();
        }



    public Claims extractUsername(String token) {

    Claims claims = Jwts.parser()
            .setSigningKey(key)
            .build()
            .parseSignedClaims(token).getPayload();

    return claims;

}


    public boolean isTokenValid(String token) {
        try{
            Claims claims = extractClaims(token);
            return claims.getSubject()!=null &&
                    claims.getExpiration()!=null&&
                    claims.getExpiration().after(new Date());
        }catch(Exception e){
            return false;
        }
    }

    public Date getExpirationTime(String token) {
        Claims claims = extractClaims(token);
        return claims.getExpiration();
    }

    public boolean  validateToken(String username, UserDetails userDetails, String token) {

        return username.equals(userDetails.getUsername())&& isTokenValid(token);
    }


    private Claims extractClaims(String token) {
        return Jwts.parser().
                verifyWith(key).
                build().
                parseSignedClaims(token).
                getPayload();
    }


}
