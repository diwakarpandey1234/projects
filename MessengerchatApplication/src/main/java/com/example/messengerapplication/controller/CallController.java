package com.example.messengerapplication.controller;


import com.example.messengerapplication.DTO.CallSignalRequest;
import com.example.messengerapplication.service.CallService;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

@RestController
public class CallController {

    private final CallService callService;

    public CallController(CallService callService) {
        this.callService = callService;
    }

    @MessageMapping("/call/start")
    public void startCall(
            Principal principal,
            CallSignalRequest callSignalRequest
    ){

        callService.startCall(
                principal.getName(),
                callSignalRequest
        );
    }


    // Accept a call
    @MessageMapping("/calls/accept")
    public void acceptCall(
            CallSignalRequest request,
            Principal principal
    ) {
        callService.acceptCall(
                principal.getName(),
                request
        );
    }


    // Reject a call
    @MessageMapping("/calls/reject")
    public void rejectCall(
            CallSignalRequest request,
            Principal principal
    ) {
        callService.rejectCall(
                principal.getName(),
                request
        );
    }

    @MessageMapping("/call/end")
    public void endCall(
            Principal principal,
            CallSignalRequest callSignalRequest
    ){


        callService.endcall(principal.getName(),callSignalRequest);

    }



}
