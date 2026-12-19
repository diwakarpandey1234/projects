package com.example.messengerapplication.util;


import com.example.messengerapplication.model.User;
import com.example.messengerapplication.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.security.Principal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
@RequiredArgsConstructor
public class WebSocketPresenceListener {

    private final UserRepository userRepository;
    private final Map<String, Set<String>> userSessions=new ConcurrentHashMap<>();

    @EventListener
    public void handleConnect(SessionConnectedEvent event) {
        SimpMessageHeaderAccessor headerAccessor = SimpMessageHeaderAccessor.wrap(event.getMessage());

        Principal principal =headerAccessor.getUser();
        String sessionId = headerAccessor.getSessionId();

        if(principal==null || sessionId==null){
            return;
        }
        String username=principal.getName();
        Set<String>sessions=userSessions.computeIfAbsent(
                username,
                key->ConcurrentHashMap.newKeySet()
        );

        synchronized (sessions) {

            boolean firstConnection = sessions.isEmpty();

            sessions.add(sessionId);

            if (firstConnection) {
                updateOnlineStatus(username, true);
            }
        }
    }

    @EventListener
    public void handleDisconnect(SessionDisconnectEvent event) {
        String sessionId=event.getSessionId();
        Principal principal=event.getUser();

        if(principal==null || sessionId==null){
            return;
        }

        String username=principal.getName();
        Set<String> sessions=userSessions.get(username);

        if(sessions==null){
            return;
        }

        sessions.remove(sessionId);
        if(sessions.isEmpty()){
            userSessions.remove(username,sessionId);

            updateOnlineStatus(username,false);
        }

    }

    private void updateOnlineStatus(String username, boolean isOnline){
        User user=userRepository.findByUsernameIgnoreCase(username);
        if(user==null){
            return;
        }

        user.setOnline(isOnline);

        if(!isOnline){
            user.setLastSeen(LocalDateTime.now());
        }
        userRepository.save(user);
    }

}
