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

import java.util.Optional;


@Service
public class MessageService {

    private final MessageRepository messageRepository;
    private final ConversationRepository conversationRepository;
    private final UserRepository userRepository;

    public MessageService(MessageRepository messageRepository, ConversationRepository conversationRepository, UserRepository userRepository) {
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

        User sender = userRepository
                .findByUsernameIgnoreCase(authenticatedUsername);

        // chcek if sender exist or not
        if(sender == null){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Sender not found");
        }

        Optional<Conversation> conversation = conversationRepository
                .findById(conversationId);
        if(conversation.get() == null){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Conversation not found");
        }
        // only sender can send message
        Long senderId = sender.getId();
        boolean isPaerticipant=conversation.get().getUserOne().getId().equals(senderId)||
                conversation.get().getUserTwo().getId().equals(senderId);
        if(!isPaerticipant){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Sender or Receiver not found");
        }

        String content=sendMessageRequest.getContent().trim();
        Message message = new Message(content,sender,conversation.get());

        Message savedMessage=messageRepository.save(message);

        return toResponse(savedMessage);

    }


    public MessageResponse sendMessage(
            String authenticatedUsername,
            Long conversationId,
            String content
    ){
        User sender = userRepository
                .findByUsernameIgnoreCase(authenticatedUsername);
        if(sender == null){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Sender not found");
        }

        Optional<Conversation> conversation = conversationRepository
                .findById(conversationId);

        if(conversation.get() == null){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Conversation not found");
        }

        Long senderId = sender.getId();


        boolean isParticipant =
                conversation.get().getId().equals(senderId) || conversation.get().getUserTwo().getId().equals(senderId);

        if(!isParticipant){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Sender or Receiver not found");
        }

        Message message = new Message();
        message.setContent(content.trim());
        message.setSender(sender);
        message.setConversation(conversation.get());

        Message savedMessage = messageRepository.save(message);

        return toResponse(savedMessage);

    }

    public Page<MessageResponse> getConversationMessages(
            String authenticatedUsername,

            Long conversationId,
            int page,int size

    ) {

        if (page < 0 || size < 1 || size > 50) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be non-negative and size must be between 1 and 50"
            );
        }
        User currentUser = userRepository
                .findByUsernameIgnoreCase(authenticatedUsername);
        if(currentUser == null){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Sender not found");
        }

        Conversation  conversation = conversationRepository
                .findById(conversationId).get();
        if(conversation == null){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Conversation not found");
        }

        Long currentUserId = currentUser.getId();
        boolean isParticipant=conversation.getUserOne().getId().equals(currentUserId)||
                conversation.getUserTwo().getId().equals(currentUserId);
        if(!isParticipant){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Sender or Receiver not found");
        }

        var pageable= PageRequest.of(page, size, Sort.by("createdAt"));

        var messages = messageRepository
                .findByConversation_IdOrderByCreatedAtAsc(
                        conversationId,
                        pageable
                );

        return messages.map(this::toResponse);
    }



    @Transactional(readOnly = true)
    public UnreadCountResponse getUnreadCount(
            String authenticatedUsername,
            Long conversationId
    ){


        User currentUser = userRepository
                .findByUsernameIgnoreCase(authenticatedUsername);
        if(currentUser == null){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Current User not found");
        }
        Optional<Conversation> conversation = conversationRepository
                .findById(conversationId);
        if(conversation.get() == null){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Conversation not found");
        }

        Long currentUserId = currentUser.getId();

        boolean isParticipant=conversation.get().getUserOne().getId().equals(currentUserId)||
                conversation.get().getUserTwo().getId().equals(currentUserId);
        if(!isParticipant){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Participant not found");
        }

        long unreadCount =
                messageRepository.countByConversation_IdAndSender_IdNotAndStatusNot(
                        conversationId,
                        currentUserId,
                        MessageStatus.READ
                );

        return new UnreadCountResponse(conversationId, unreadCount);


    }




    @Transactional
    public MessageResponse markMessageAsRead(
            String authenticationUsername,
            Long conversationId,
            Long messageId
    ){

        User currentUser = userRepository
                .findByUsernameIgnoreCase(authenticationUsername);
        if(currentUser == null){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Current User not found");
        }

        Optional<Conversation> conversation = Optional.of(conversationRepository
                .findById(conversationId).get());

        if(conversation == null){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Conversation not found");
        }

        Long currentUserId = currentUser.getId();

        boolean isParticipant=conversation.get().getUserOne().getId().equals(currentUserId)
                || conversation.get().getUserTwo().getId().equals(currentUserId);


        Optional<Message> message = Optional.of(messageRepository
                .findByIdAndConversation_Id(messageId, conversationId)).get();
        if(message.get() == null){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Message not found");
        }

        if(message.get().getSender().getId().equals(currentUserId)){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Sender  can  not mark message as read");
        }

        if (message.get().getStatus() != MessageStatus.READ) {
            message.get().setStatus(MessageStatus.READ);
        }

        Message savedMessage = messageRepository.save(message.get());

        return toResponse(savedMessage);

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

}
