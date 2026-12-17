package com.example.messengerapplication.service;

import com.example.messengerapplication.DTO.MessageResponse;
import com.example.messengerapplication.DTO.SendMessageRequest;
import com.example.messengerapplication.DTO.UnreadCountResponse;
import com.example.messengerapplication.model.Conversation;
import com.example.messengerapplication.model.Message;
import com.example.messengerapplication.model.MessageStatus;
import com.example.messengerapplication.model.User;
import com.example.messengerapplication.repository.ConversationRepository;
import com.example.messengerapplication.repository.MessageRepository;
import com.example.messengerapplication.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MessageService {

    private final MessageRepository messageRepository;
    private final ConversationRepository conversationRepository;
    private final UserRepository userRepository;

    public MessageService(
            MessageRepository messageRepository,
            ConversationRepository conversationRepository,
            UserRepository userRepository
    ) {
        this.messageRepository = messageRepository;
        this.conversationRepository = conversationRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public MessageResponse sendMessage(
            String authenticatedUsername,
            Long conversationId,
            SendMessageRequest sendMessageRequest
    ) {
        return sendMessage(authenticatedUsername, conversationId, sendMessageRequest.getContent());
    }

    @Transactional
    public MessageResponse sendMessage(
            String authenticatedUsername,
            Long conversationId,
            String content
    ) {

        System.out.println("At MessageResponseService");
        User sender = findUserOrThrow(authenticatedUsername);
        Conversation conversation = findConversationForParticipantOrThrow(conversationId, sender.getId());

        String trimmedContent = content == null ? "" : content.trim();
        if (trimmedContent.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message cannot be blank");
        }

        Message message = new Message(trimmedContent, sender, conversation);
        Message savedMessage = messageRepository.save(message);

        return toResponse(savedMessage);
    }

    @Transactional(readOnly = true)
    public Page<MessageResponse> getConversationMessages(
            String authenticatedUsername,
            Long conversationId,
            int page,
            int size
    ) {
        if (page < 0 || size < 1 || size > 50) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be non-negative and size must be between 1 and 50"
            );
        }

        User currentUser = findUserOrThrow(authenticatedUsername);
        findConversationForParticipantOrThrow(conversationId, currentUser.getId());

        var pageable = PageRequest.of(page, size, Sort.by("createdAt"));
        var messages = messageRepository.findByConversation_IdOrderByCreatedAtAsc(
                conversationId,
                pageable
        );

        return messages.map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public UnreadCountResponse getUnreadCount(
            String authenticatedUsername,
            Long conversationId
    ) {
        User currentUser = findUserOrThrow(authenticatedUsername);
        findConversationForParticipantOrThrow(conversationId, currentUser.getId());

        long unreadCount = messageRepository.countByConversation_IdAndSender_IdNotAndStatusNot(
                conversationId,
                currentUser.getId(),
                MessageStatus.READ
        );

        return new UnreadCountResponse(conversationId, unreadCount);
    }

    @Transactional
    public MessageResponse markMessageAsRead(
            String authenticatedUsername,
            Long conversationId,
            Long messageId
    ) {
        User currentUser = findUserOrThrow(authenticatedUsername);
        findConversationForParticipantOrThrow(conversationId, currentUser.getId());

        Message message = messageRepository.findByIdAndConversation_Id(messageId, conversationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Message not found"));

        if (message.getSender().getId().equals(currentUser.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Sender cannot mark message as read");
        }

        if (message.getStatus() != MessageStatus.READ) {
            message.setStatus(MessageStatus.READ);
        }

        Message savedMessage = messageRepository.save(message);
        return toResponse(savedMessage);
    }

    private User findUserOrThrow(String username) {
        User user = userRepository.findByUsernameIgnoreCase(username);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found");
        }
        return user;
    }

    private Conversation findConversationForParticipantOrThrow(Long conversationId, Long userId) {
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Conversation not found"));

        boolean isParticipant = conversation.getUserOne().getId().equals(userId)
                || conversation.getUserTwo().getId().equals(userId);
        if (!isParticipant) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not a participant in this conversation");
        }
        return conversation;
    }

    private MessageResponse toResponse(Message message) {
        return new MessageResponse(
                message.getId(),
                message.getConversation().getId(),
                message.getSender().getId(),
                message.getSender().getUsername(),
                message.getContent(),
                message.getCreatedAt(),
                message.getStatus()
        );
    }

    @Transactional
    public MessageResponse markAsDelivered(String authenticatedUsername, Long conversationId, Long messageId) {
        User currentUser = findUserOrThrow(authenticatedUsername);
        findConversationForParticipantOrThrow(conversationId, currentUser.getId());

        Message message = messageRepository.findByIdAndConversation_Id(messageId, conversationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Message not found"));

        if (message.getSender().getId().equals(currentUser.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Sender cannot mark message as delivered");
        }

        if (message.getStatus() == MessageStatus.SENT) {
            message.setStatus(MessageStatus.DELIVERED);
        }

        return toResponse(messageRepository.save(message));
    }
}





//package com.example.messengerapplication.service;
//
//import com.example.messengerapplication.DTO.MessageResponse;
//import com.example.messengerapplication.DTO.SendMessageRequest;
//import com.example.messengerapplication.DTO.UnreadCountResponse;
//import com.example.messengerapplication.model.Conversation;
//import com.example.messengerapplication.model.Message;
//import com.example.messengerapplication.model.MessageStatus;
//import com.example.messengerapplication.model.User;
//import com.example.messengerapplication.repository.ConversationRepository;
//import com.example.messengerapplication.repository.MessageRepository;
//import com.example.messengerapplication.repository.UserRepository;
//import org.springframework.data.domain.Page;
//import org.springframework.data.domain.PageRequest;
//import org.springframework.data.domain.Sort;
//import org.springframework.http.HttpStatus;
//import org.springframework.stereotype.Service;
//import org.springframework.transaction.annotation.Transactional;
//import org.springframework.web.server.ResponseStatusException;
//
//@Service
//public class MessageService {
//
//    private final MessageRepository messageRepository;
//    private final ConversationRepository conversationRepository;
//    private final UserRepository userRepository;
//
//    public MessageService(
//            MessageRepository messageRepository,
//            ConversationRepository conversationRepository,
//            UserRepository userRepository
//    ) {
//        this.messageRepository = messageRepository;
//        this.conversationRepository = conversationRepository;
//        this.userRepository = userRepository;
//    }
//
//    @Transactional
//    public MessageResponse sendMessage(
//            String authenticatedUsername,
//            Long conversationId,
//            SendMessageRequest sendMessageRequest
//    ) {
//
//        System.out.println("Calling sendmessage from MessageController");
//        return sendMessage(authenticatedUsername, conversationId, sendMessageRequest.getContent());
//    }
//
//    @Transactional
//    public MessageResponse sendMessage(
//            String authenticatedUsername,
//            Long conversationId,
//            String content
//    ) {
//
//        System.out.println("At MessageResponseService");
//        User sender = findUserOrThrow(authenticatedUsername);
//        Conversation conversation = findConversationForParticipantOrThrow(conversationId, sender.getId());
//
//        String trimmedContent = content == null ? "" : content.trim();
//        if (trimmedContent.isEmpty()) {
//            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message cannot be blank");
//        }
//
//        Message message = new Message(trimmedContent, sender, conversation);
//        Message savedMessage = messageRepository.saveAndFlush(message);
//
//        return toResponse(savedMessage);
//    }
//
//    @Transactional(readOnly = true)
//    public Page<MessageResponse> getConversationMessages(
//            String authenticatedUsername,
//            Long conversationId,
//            int page,
//            int size
//    ) {
//        if (page < 0 || size < 1 || size > 50) {
//            throw new ResponseStatusException(
//                    HttpStatus.BAD_REQUEST,
//                    "Page must be non-negative and size must be between 1 and 50"
//            );
//        }
//
//        User currentUser = findUserOrThrow(authenticatedUsername);
//        findConversationForParticipantOrThrow(conversationId, currentUser.getId());
//
//        var pageable = PageRequest.of(page, size, Sort.by("createdAt"));
//        var messages = messageRepository.findByConversation_IdOrderByCreatedAtAsc(
//                conversationId,
//                pageable
//        );
//
//        return messages.map(this::toResponse);
//    }
//
//    @Transactional(readOnly = true)
//    public UnreadCountResponse getUnreadCount(
//            String authenticatedUsername,
//            Long conversationId
//    ) {
//        User currentUser = findUserOrThrow(authenticatedUsername);
//        findConversationForParticipantOrThrow(conversationId, currentUser.getId());
//
//        long unreadCount = messageRepository.countByConversation_IdAndSender_IdNotAndStatusNot(
//                conversationId,
//                currentUser.getId(),
//                MessageStatus.READ
//        );
//
//        return new UnreadCountResponse(conversationId, unreadCount);
//    }
//
//    @Transactional
//    public MessageResponse markMessageAsRead(
//            String authenticatedUsername,
//            Long conversationId,
//            Long messageId
//    ) {
//        User currentUser = findUserOrThrow(authenticatedUsername);
//        findConversationForParticipantOrThrow(conversationId, currentUser.getId());
//
//        Message message = messageRepository.findByIdAndConversation_Id(messageId, conversationId)
//                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Message not found"));
//
//        if (message.getSender().getId().equals(currentUser.getId())) {
//            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Sender cannot mark message as read");
//        }
//
//        if (message.getStatus() != MessageStatus.READ) {
//            message.setStatus(MessageStatus.READ);
//        }
//
//        Message savedMessage = messageRepository.save(message);
//        return toResponse(savedMessage);
//    }
//
//    private User findUserOrThrow(String username) {
//        User user = userRepository.findByUsernameIgnoreCase(username);
//        if (user == null) {
//            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found");
//        }
//        return user;
//    }
//
//    private Conversation findConversationForParticipantOrThrow(Long conversationId, Long userId) {
//        Conversation conversation = conversationRepository.findById(conversationId)
//                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Conversation not found"));
//
//        boolean isParticipant = conversation.getUserOne().getId().equals(userId)
//                || conversation.getUserTwo().getId().equals(userId);
//        if (!isParticipant) {
//            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not a participant in this conversation");
//        }
//        return conversation;
//    }
//
//    private MessageResponse toResponse(Message message) {
//        return new MessageResponse(
//                message.getId(),
//                message.getConversation().getId(),
//                message.getSender().getId(),
//                message.getSender().getUsername(),
//                message.getContent(),
//                message.getCreatedAt(),
//                message.getStatus()
//        );
//    }
//
//    @Transactional
//    public void markAsDelivered(String authenticatedUsername, Long conversationId, Long messageId) {
//        User currentUser = findUserOrThrow(authenticatedUsername);
//        findConversationForParticipantOrThrow(conversationId, currentUser.getId());
//
//        Message message = messageRepository.findByIdAndConversation_Id(messageId, conversationId)
//                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Message not found"));
//
//        if (message.getSender().getId().equals(currentUser.getId())) {
//            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Sender cannot mark message as delivered");
//        }
//
//        if (message.getStatus() == MessageStatus.SENT) {
//            message.setStatus(MessageStatus.DELIVERED);
//            messageRepository.save(message);
//        }
//    }
//}
