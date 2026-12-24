package com.example.messengerapplication.DTO;



import com.example.messengerapplication.model.CallType;
import com.example.messengerapplication.model.CallSignalType;

public record CallSignalRequest(

        String callId,

        Long conversationId,

        Long receiverId,

        CallType callType,

        CallSignalType signalType,

        String sdp,

        String candidate,

        String sdpMid,

        Integer sdpMLineIndex

) {}
