package com.example.messengerapplication.service;

import com.example.messengerapplication.DTO.ConversationResponse;
import com.example.messengerapplication.model.Conversation;
import com.example.messengerapplication.model.User;
import com.example.messengerapplication.repository.ConversationRepository;
import com.example.messengerapplication.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ConversationService {

    private final ConversationRepository conversationRepository;
    private final UserRepository userRepository;

    public ConversationService(ConversationRepository conversationRepository, UserRepository userRepository) {
        this.conversationRepository = conversationRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public CreateResult createConversation(
            String authenticatedUsername,
            Long participantUserId
    ) {
        User currentUser = userRepository.findByUsernameIgnoreCase(authenticatedUsername);
        if (currentUser == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found");
        }

        if (currentUser.getId().equals(participantUserId)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "You cannot create a conversation with yourself"
            );
        }

        User participant = userRepository.findById(participantUserId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Participant not found"
                ));

        User userOne;
        User userTwo;
        if (currentUser.getId() < participant.getId()) {
            userOne = currentUser;
            userTwo = participant;
        } else {
            userOne = participant;
            userTwo = currentUser;
        }

        var existingConversation = conversationRepository
                .findByUserOne_IdAndUserTwo_Id(userOne.getId(), userTwo.getId());

        if (existingConversation.isPresent()) {
            return new CreateResult(
                    toResponse(existingConversation.get(), currentUser.getId()),
                    false
            );
        }

        Conversation conversation = new Conversation(userOne, userTwo);
        Conversation saved = conversationRepository.save(conversation);

        return new CreateResult(toResponse(saved, currentUser.getId()), true);
    }

    private ConversationResponse toResponse(Conversation conversation, Long currentUserId) {
        User otherUser = conversation.getUserOne().getId().equals(currentUserId)
                ? conversation.getUserTwo()
                : conversation.getUserOne();

        return new ConversationResponse(
                conversation.getId(),
                otherUser.getId(),
                otherUser.getUsername(),
                conversation.getCreatedAt()
        );
    }

    public record CreateResult(
            ConversationResponse conversation,
            boolean created) {
    }

    @Transactional(readOnly = true)
    public Page<ConversationResponse> getMyConversations(
            String authenticatedUsername,
            int page,
            int size
    ) {
        if (page < 0 || size < 1 || size > 50) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be non-negative and size must be between 1 and 50"
            );
        }

        User currentUser = userRepository.findByUsernameIgnoreCase(authenticatedUsername);
        if (currentUser == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found");
        }

        var pageable = PageRequest.of(page, size);

        var conversationPage = conversationRepository.findByUserOne_IdOrUserTwo_Id(
                currentUser.getId(),
                currentUser.getId(),
                pageable
        );

        return conversationPage.map(conversation ->
                toResponse(conversation, currentUser.getId())
        );
    }
}
