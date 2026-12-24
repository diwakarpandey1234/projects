package com.example.messengerapplication.DTO;




import com.example.messengerapplication.model.CallType;
import com.example.messengerapplication.model.CallSignalType;
import com.example.messengerapplication.model.CallStatus;

public record CallEventResponse(

        String callId,

        Long conversationId,

        Long senderId,

        String senderUsername,

        CallType callType,

        CallStatus status,

        CallSignalType signalType,

        String sdp,

        String candidate,

        String sdpMid,

        Integer sdpMLineIndex

) {}
