package com.example.messengerapplication.service;


import com.example.messengerapplication.DTO.ConversationResponse;
import com.example.messengerapplication.DTO.UnreadCountResponse;
import com.example.messengerapplication.model.Conversation;
import com.example.messengerapplication.model.User;
import com.example.messengerapplication.repository.ConversationRepository;
import com.example.messengerapplication.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;




@Service
public class ConversationService {

    private final ConversationRepository conversationRepository;
    private final UserRepository userRepository;
    private final MessageService messageService;

    public ConversationService(ConversationRepository conversationRepository, UserRepository userRepository, MessageService messageService) {
        this.conversationRepository = conversationRepository;
        this.userRepository = userRepository;
        this.messageService = messageService;
    }

    @Transactional
    public CreateResult createConversation(
            String authenticatedUsername,
            Long participantUserId
    ){

        User currentUser = userRepository.findByUsernameIgnoreCase(authenticatedUsername);

//        User currentUser = userRepository
//                .findByUsernameIgnoreCase(authenticatedUsername)
//                .orElseThrow(() -> new ResponseStatusException(
//                        HttpStatus.NOT_FOUND,
//                        "Authenticated user not found"
//                ));

        if(currentUser == null){throw new ResponseStatusException(HttpStatus.BAD_REQUEST);}


        if (currentUser.getId().equals(participantUserId)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "You cannot create a conversation with yourself");
        }

        Optional<User> participant = Optional.of(userRepository.
                findById(participantUserId).
                orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Participant not found")));
//        if(participant == null){
//            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Participant not found");
//        }

        User userOne;
        User userTwo;
        if (currentUser.getId() < participant.get().getId()) {
            userOne = currentUser;
            userTwo = participant.get();
        } else {
            userOne = participant.get();
            userTwo = currentUser;
        }

       // var pageable = PageRequest.of(page, size);


        var existingConversation=conversationRepository.
                findByUserOne_IdAndUserTwo_Id(userOne.getId(),
                        userTwo.getId()

                );



        if(existingConversation.isPresent()){
            return new CreateResult(
                    toResponse(existingConversation.get(),currentUser.getId()),false
            );
        }

        Conversation conversation = new Conversation(userOne, userTwo);
        Conversation saved = conversationRepository.save(conversation);

        return new CreateResult(toResponse(saved, currentUser.getId()),
                true);
    }



    @GetMapping("/{conversationId}/unread-count")
    public ResponseEntity<UnreadCountResponse> getUnreadCount(
            Authentication authentication,
            @PathVariable Long conversationId) {

        UnreadCountResponse response = messageService.getUnreadCount(
                authentication.getName(),
                conversationId
        );

        return ResponseEntity.ok(response);
    }



    private ConversationResponse toResponse(Conversation conversation, Long currentUserId) {
        User otherUser=conversation.getUserOne().
                getId().equals(currentUserId)?
                conversation.getUserTwo():
                conversation.getUserOne();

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
    public Page<ConversationResponse> getMyConversations(String authenticatedUsername,
                                                         int page,
                                                         int size
                                                         ) {

        if(page < 0 || size < 0 || size>50){
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be non-negative and size must be between 1 and 50"
            );
        }

        User currentUser = userRepository
                .findByUsernameIgnoreCase(authenticatedUsername);

        if(currentUser == null){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "User not found");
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
