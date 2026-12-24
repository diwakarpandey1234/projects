package com.example.messengerapplication.service;


import com.example.messengerapplication.DTO.CallSignalRequest;
import com.example.messengerapplication.model.CallStatus;
import com.example.messengerapplication.model.Conversation;
import com.example.messengerapplication.model.User;
import com.example.messengerapplication.repository.ConversationRepository;
import com.example.messengerapplication.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.jspecify.annotations.NonNull;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashSet;
import java.util.Set;

@Service
public class CallService {

    private final UserRepository userRepository;
    private final ConversationRepository conversationRepository;

    private static final Set<CallStatus>ACTIVE_STATUS = Set.of(
            CallStatus.ACCEPTED,
            CallStatus.RINGING
    );

    public CallService(UserRepository userRepository, ConversationRepository conversationRepository) {
        this.userRepository = userRepository;
        this.conversationRepository = conversationRepository;
    }


    @Transactional
    public void startCall(
            String username,
            CallSignalRequest callSignalRequest
    ){

        User caller=findUser(username);

        if(callSignalRequest==null ||
                callSignalRequest.conversationId()==null||
                callSignalRequest.receiverId()==null ||
                callSignalRequest.callType()==null){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid call signal request");
        }

        Conversation conversation = conversationRepository
                .findById(callSignalRequest.conversationId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Conversation not found"
                ));


        Long userOneId = conversation.getUserOne().getId();
        Long userTwoId = conversation.getUserTwo().getId();

        User receiver;
        if(caller.getId().equals(userOneId)){
            receiver=conversation.getUserTwo();
        }else if(caller.getId().equals(userTwoId)){
            receiver=conversation.getUserOne();
        }else {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not a member of this conversation"
            );
        }



        if(!receiver.getId().equals(callSignalRequest.receiverId())){
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid receiver for this conversation"
            );
        }




    }





    private @NonNull User findUser(String username) {

        User user= userRepository.findByUsernameIgnoreCase(username);
        if(user==null){
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        }
        return user;
    }

}
