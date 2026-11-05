package com.example.messengerapplication.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
public class WebSocketSendMessageRequest {

    @NotBlank(message ="Messeges can not be blank")
    @Size(max = 500, message = "Messeges cannot exceed the character by 500")
    private String content;
}
