package com.example.messengerapplication.service;


import com.example.messengerapplication.DTO.CallEventResponse;
import com.example.messengerapplication.DTO.CallSignalRequest;
import com.example.messengerapplication.model.*;
import com.example.messengerapplication.repository.CallSessionRepository;
import com.example.messengerapplication.repository.ConversationRepository;
import com.example.messengerapplication.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.jspecify.annotations.NonNull;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Set;






@Service
public class CallService {

    private final UserRepository userRepository;
    private final SimpMessagingTemplate messagingTemplate;
    private final ConversationRepository conversationRepository;
    private final CallSessionRepository callSessionRepository;

    private static final Set<CallStatus>ACTIVE_STATUS = Set.of(
            CallStatus.ACCEPTED,
            CallStatus.RINGING
    );

    public CallService(UserRepository userRepository, SimpMessagingTemplate messagingTemplate, ConversationRepository conversationRepository, CallSessionRepository callSessionRepository) {
        this.userRepository = userRepository;
        this.messagingTemplate = messagingTemplate;
        this.conversationRepository = conversationRepository;
        this.callSessionRepository = callSessionRepository;
    }





    // start call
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

        if (callSessionRepository.existsActiveCall(
                caller.getId(), ACTIVE_STATUS)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "You already have an active call"
            );
        }


        if (callSessionRepository.existsActiveCall(
                receiver.getId(), ACTIVE_STATUS)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Receiver is currently busy"
            );
        }


        CallSession call = new CallSession();

        call.setConversation(conversation);
        call.setCaller(caller);
        call.setReceiver(receiver);
        call.setCallType(callSignalRequest.callType());
        call.setStatus(CallStatus.RINGING);

        CallSession savedCall = callSessionRepository.saveAndFlush(call);

        CallEventResponse event = createEvent(
                savedCall,
                receiver,
                CallSignalType.INCOMING_CALL,
                null, null, null, null
        );

        sendToUser(receiver.getUsername(), event);
    }









    // accept call
    @Transactional
    public void acceptCall(
            String username,
            CallSignalRequest callSignalRequest
    ){


        User receiver=findUser(username);
        CallSession call=findCall(callSignalRequest.callId());

        verifyReceiver(call, receiver);

        if(call.getStatus()!=CallStatus.RINGING){
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "call is no longer ringing"
            );
        }

        if (callSessionRepository.existsActiveCall(
                receiver.getId(), ACTIVE_STATUS)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "You already have another active call"
            );
        }


        call.setStatus(CallStatus.ACCEPTED);
        call.setAcceptedAt(LocalDateTime.now());

        callSessionRepository.save(call);

        sendToUser(
                call.getCaller().getUsername(),
                createEvent(
                        call,
                        receiver,
                        CallSignalType.CALL_ACCEPTED,
                        null, null, null, null
                )
        );

    }






    // send sdp request
    @Transactional
    public void sendOffer(
            String username,
            CallSignalRequest callSignalRequest
    ){


        User sender=findUser(username);
        CallSession call=findCall(callSignalRequest.callId());
        verifyParticipant(call, sender);

        requireAccepted(call);

        if(callSignalRequest.sdp()==null ||
                callSignalRequest.sdp().isBlank() ||
                callSignalRequest.sdp().length()>100000
        ){
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid SDP offer"
            );
        }

        sendToOtherParticipant(
                call,
                sender,
                createEvent(
                        call,
                        sender,
                        CallSignalType.OFFER,
                        callSignalRequest.sdp(),
                        null, null, null
                )
        );
    }








    // 6. FORWARD ICE CANDIDATE
    @Transactional
    public void sendIceCandidate(
            String username,
            CallSignalRequest request
    ) {

        User sender = findUser(username);

        CallSession call = findCall(request.callId());

        verifyParticipant(call, sender);
        requireAccepted(call);

        if(request.candidate()==null ||
           request.candidate().isBlank() ||
           request.candidate().length()>100000){
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid candidate request");
        }

        sendToOtherParticipant(
                call,
                sender,
                createEvent(
                        call,
                        sender,
                        CallSignalType.ICE_CANDIDATE,
                        null,
                        request.candidate(),
                        request.sdpMid(),
                        request.sdpMLineIndex()
                )
        );

    }







    @Transactional
    public void sendAnswer(
            String username,
            CallSignalRequest callSignalRequest
    ){

        User sender=findUser(username);
        CallSession call=findCall(callSignalRequest.callId());

        verifyParticipant(call, sender);
        requireAccepted(call);

        if (callSignalRequest.sdp() == null || callSignalRequest.sdp().isBlank()
                || callSignalRequest.sdp().length() > 100_000) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid SDP answer"
            );
        }


        sendToOtherParticipant(
                call,
                sender,
                createEvent(
                        call,
                        sender,
                        CallSignalType.ANSWER,
                        callSignalRequest.sdp(),
                        null, null, null
                )
        );


    }







    // end call
    @Transactional
    public void endcall(
            String username,
            CallSignalRequest callSignalRequest
    ){

        User  sender=findUser(username);
        CallSession call=findCall(callSignalRequest.callId());
        verifyParticipant(call, sender);
       // requireAccepted(call);

        if (!ACTIVE_STATUS.contains(call.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Call has already ended"
            );
        }

        LocalDateTime now = LocalDateTime.now();

        call.setStatus(CallStatus.ENDED);
        call.setEndedAt(now);

        if(call.getAcceptedAt()==null){

            call.setDurationSeconds(
                    Duration.between(
                            call.getAcceptedAt(),now
                    ).getSeconds()
            );
        }else {
            call.setDurationSeconds(0L);
        }


        callSessionRepository.save(call);

        sendToOtherParticipant(
                call,
                sender,
                createEvent(
                        call,
                        sender,
                        CallSignalType.CALL_ENDED,
                        null, null, null, null
                )
        );

    }







    private void requireAccepted(CallSession call){

          if(!call.getStatus().equals(CallStatus.ACCEPTED)){
              throw new ResponseStatusException(
                      HttpStatus.CONFLICT,
                      "call is no longer accepting"
              );
          }
    }





    private void verifyParticipant(CallSession call, User participant){

        boolean participantExists = call.getReceiver().getId().equals(participant.getId())||
                                    call.getCaller().getId().equals(participant.getId());

        if(!participantExists){
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "You are not a member of this conversation"
            );
        }


    }






    private void verifyReceiver(CallSession call, User receiver){


         if(!receiver.getId().equals(call.getReceiver().getId())){
             throw new ResponseStatusException(
                     HttpStatus.FORBIDDEN,
                     "Only receivers can accept calls"
             );


         }
    }









    // 3. REJECT CALL
    @Transactional
    public void rejectCall(
            String username,
            CallSignalRequest request
    ) {

        User receiver = findUser(username);

        CallSession call = findCall(request.callId());

        verifyReceiver(call, receiver);

        if (call.getStatus() != CallStatus.RINGING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Call is no longer ringing"
            );
        }

        call.setStatus(CallStatus.REJECTED);
        call.setEndedAt(LocalDateTime.now());

        callSessionRepository.save(call);

        sendToUser(
                call.getCaller().getUsername(),
                createEvent(
                        call,
                        receiver,
                        CallSignalType.CALL_REJECTED,
                        null, null, null, null
                )
        );
    }











    private CallSession findCall(String callId) {

        if (callId == null || callId.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Call ID is required"
            );
        }

        return callSessionRepository.findByCallId(callId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Call not found"
                ));
    }










    private CallEventResponse createEvent(
            CallSession call,
            User eventSender,
            CallSignalType signalType,
            String sdp,
            String candidate,
            String sdpMid,
            Integer sdpMLineIndex
    ) {

        return new CallEventResponse(
                call.getCallId(),
                call.getConversation().getId(),
                eventSender.getId(),
                eventSender.getUsername(),
                call.getCallType(),
                call.getStatus(),
                signalType,
                sdp,
                candidate,
                sdpMid,
                sdpMLineIndex
        );
    }








    private void sendToUser(
            String username,
            CallEventResponse event
    ) {

        messagingTemplate.convertAndSendToUser(
                username,
                "/queue/calls",
                event
        );
    }






    private void sendToOtherParticipant(
            CallSession call,
            User sender,
            CallEventResponse event
    ) {

        User receiver = call.getCaller().getId().equals(sender.getId())
                ? call.getReceiver()
                : call.getCaller();

        sendToUser(receiver.getUsername(), event);
    }






    private @NonNull User findUser(String username) {

        User user= userRepository.findByUsernameIgnoreCase(username);
        if(user==null){
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        }
        return user;
    }



}
