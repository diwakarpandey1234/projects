package com.example.messengerapplication.security;

import com.example.messengerapplication.model.Conversation;
import com.example.messengerapplication.model.User;
import org.springframework.messaging.Message;

import com.example.messengerapplication.repository.ConversationRepository;
import com.example.messengerapplication.repository.UserRepository;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

import java.security.Principal;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


@Component
public class WebSocketAuthorizationInterceptor implements ChannelInterceptor {

    private static final String USER_CONVERSATIONS_QUEUE = "/user/queue/conversations";

    private final Pattern CONVERSATION_PATTERN = Pattern.compile("^/topic/conversations/(\\d+)$");

    private final UserRepository userRepository;
    private final ConversationRepository conversationRepository;

    public WebSocketAuthorizationInterceptor(UserRepository userRepository, ConversationRepository conversationRepository) {
        this.userRepository = userRepository;
        this.conversationRepository = conversationRepository;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {

        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if(accessor!=null) {

            StompCommand command = accessor.getCommand();

            if (StompCommand.SEND.equals(command)) {
                if (accessor.getUser() == null) {
                    throw new AccessDeniedException("Authentication is required");
                }
                String destination = accessor.getDestination();
                if (destination == null || !destination.startsWith("/app/")) {
                    throw new AccessDeniedException(
                            "Publishing to this destination is not allowed"
                    );
                }


            }

            if (StompCommand.SUBSCRIBE.equals(command)) {
                Principal principal = accessor.getUser();

                if (principal == null) {
                    throw new AccessDeniedException(
                            "Authentication is required"
                    );
                }

                String destination = accessor.getDestination();
                if (destination == null) {
                    throw new AccessDeniedException(
                            "Subscription destination is required"
                    );
                }

                // personal queue: "a new conversation was opened with you"
                if (USER_CONVERSATIONS_QUEUE.equals(destination)) {
                    return message;
                }

                Matcher matcher =
                        CONVERSATION_PATTERN.matcher(destination);

                if (!matcher.matches()) {
                    throw new AccessDeniedException(
                            "Subscription destination is not allowed"
                    );
                }
                Long conversationId = Long.parseLong(matcher.group(1));
                User currentUser = userRepository
                        .findByUsernameIgnoreCase(principal.getName());
                if (currentUser == null) {
                    throw new UsernameNotFoundException("Current User Not Found with this name  WEBSOCKETAUTHORIZATIONINTERCEPTOR");
                }

                Optional<Conversation> conversation = conversationRepository
                        .findById(conversationId);

                if (conversation.isEmpty()) {
                    throw new AccessDeniedException("Conversation not found");
                }

                Long currentUserId = currentUser.getId();
                boolean isParticipant = conversation.get().getUserOne().getId().equals(currentUserId) ||
                        conversation.get().getUserTwo().getId().equals(currentUserId);

                if (!isParticipant) {
                    throw new AccessDeniedException(
                            "You are not a participant in this conversation"
                    );
                }
            }
        }

        return message;


    }
}











//package com.example.messengerapplication.security;
//
//import com.example.messengerapplication.model.Conversation;
//import com.example.messengerapplication.model.User;
//import org.springframework.messaging.Message;
//
//import com.example.messengerapplication.repository.ConversationRepository;
//import com.example.messengerapplication.repository.UserRepository;
//import org.springframework.messaging.MessageChannel;
//import org.springframework.messaging.simp.stomp.StompCommand;
//import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
//import org.springframework.messaging.support.ChannelInterceptor;
//import org.springframework.messaging.support.MessageHeaderAccessor;
//import org.springframework.security.access.AccessDeniedException;
//import org.springframework.security.core.userdetails.UsernameNotFoundException;
//import org.springframework.stereotype.Component;
//
//import java.security.Principal;
//import java.util.Optional;
//import java.util.regex.Matcher;
//import java.util.regex.Pattern;
//
//
//@Component
//public class WebSocketAuthorizationInterceptor implements ChannelInterceptor {
//
//    private final Pattern CONVERSATION_PATTERN = Pattern.compile("^/topic/conversations/(\\d+)$");
//
//    private final UserRepository userRepository;
//    private final ConversationRepository conversationRepository;
//
//    public WebSocketAuthorizationInterceptor(UserRepository userRepository, ConversationRepository conversationRepository) {
//        this.userRepository = userRepository;
//        this.conversationRepository = conversationRepository;
//    }
//
//    @Override
//    public Message<?> preSend(Message<?> message, MessageChannel channel) {
//
//         StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
//
//         if(accessor==null){
//             return message;
//         }
//
//        StompCommand command = accessor.getCommand();
//
//         if(StompCommand.SEND.equals(command)){
//             if (accessor.getUser() == null) {
//                 throw new AccessDeniedException("Authentication is required");
//             }
//             String destination = accessor.getDestination();
//             if (destination == null || !destination.startsWith("/app/")) {
//                 throw new AccessDeniedException(
//                         "Publishing to this destination is not allowed"
//                 );
//             }
//
//
//         }
//
//         if(StompCommand.SUBSCRIBE.equals(command)) {
//             Principal principal = accessor.getUser();
//
//             if (principal == null) {
//                 throw new AccessDeniedException(
//                         "Authentication is required"
//                 );
//             }
//
//             String destination = accessor.getDestination();
//             if (destination == null) {
//                 throw new AccessDeniedException(
//                         "Subscription destination is required"
//                 );
//             }
//             Matcher matcher =
//                     CONVERSATION_PATTERN.matcher(destination);
//
//             if (!matcher.matches()) {
//                 throw new AccessDeniedException(
//                         "Subscription destination is not allowed"
//                 );
//             }
//             Long conversationId = Long.parseLong(matcher.group(1));
//             User currentUser = userRepository
//                     .findByUsernameIgnoreCase(principal.getName());
//             if (currentUser == null) {
//                 throw new UsernameNotFoundException("Current User Not Found with this name  WEBSOCKETAUTHORIZATIONINTERCEPTOR");
//             }
//
//             Optional<Conversation> conversation = conversationRepository
//                     .findById(conversationId);
//
//             if (conversation.isEmpty()) {
//                 throw new AccessDeniedException("Conversation not found");
//             }
//
//             Long currentUserId = currentUser.getId();
//             boolean isParticipant = conversation.get().getUserOne().getId().equals(currentUserId) ||
//                     conversation.get().getUserTwo().getId().equals(currentUserId);
//
//             if (!isParticipant) {
//                 throw new AccessDeniedException(
//                         "You are not a participant in this conversation"
//                 );
//             }
//         }
//
//
//         return message;
//
//
//    }
//}
