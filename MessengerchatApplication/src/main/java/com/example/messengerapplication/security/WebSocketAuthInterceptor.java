package com.example.messengerapplication.security;

import com.example.messengerapplication.service.JwtService;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Component;
import java.net.http.HttpHeaders;

@Component
public class WebSocketAuthInterceptor implements ChannelInterceptor {

    private final UserDetailsService userDetailsService;
    private final JwtService jwtService;

    public WebSocketAuthInterceptor(UserDetailsService userDetailsService, JwtService jwtService) {
        this.userDetailsService = userDetailsService;
        this.jwtService = jwtService;
    }
    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {

        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(
                (org.springframework.messaging.Message<?>) message,
                StompHeaderAccessor.class
        );

        if(accessor==null){
            return message;
        }

        if(StompCommand.CONNECT.equals(accessor.getCommand())){
            String authorizationHeader =
                    accessor.getFirstNativeHeader("Authorization");

            if(authorizationHeader==null || !authorizationHeader.startsWith("Bearer ")){
                throw new AccessDeniedException(
                        "Missing or invalid Authorization header");
            }

            String token = authorizationHeader.substring(7);
            try{
                String username = jwtService.extractUsername(token);

                if (username == null) {
                    throw new AccessDeniedException("Invalid JWT");
                }

                UserDetails userDetails =
                        userDetailsService.loadUserByUsername(username);

                if (!jwtService.isTokenValid(token)) {
                    throw new AccessDeniedException("Invalid or expired JWT");
                }
                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(
                                userDetails,
                                null,
                                userDetails.getAuthorities()
                        );

                accessor.setUser(authentication);

            } catch (AccessDeniedException ex) {
                throw ex;
            } catch (Exception ex) {
                throw new AccessDeniedException("WebSocket authentication failed");
            }


        }
        return message;
    }

}

