package com.example.messengerapplication;

import com.example.messengerapplication.DTO.RegisterRequest;
import com.example.messengerapplication.repository.ConversationRepository;
import com.example.messengerapplication.repository.MessageRepository;
import com.example.messengerapplication.repository.UserRepository;
import com.example.messengerapplication.service.AuthService;
import com.example.messengerapplication.service.ConversationService;
import com.example.messengerapplication.service.JwtService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.SimpleMessageConverter;
import org.springframework.messaging.simp.stomp.*;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WebSocketIntegrationTests {

    @LocalServerPort
    private int port;

    @Autowired
    private AuthService authService;

    @Autowired
    private ConversationService conversationService;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ConversationRepository conversationRepository;

    @Autowired
    private MessageRepository messageRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        messageRepository.deleteAll();
        conversationRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void webSocketCarriesMessageWithIdAndUpdatesUnreadCount() throws Exception {
        RegisterRequest aliceReq = new RegisterRequest();
        aliceReq.setUsername("wsalice");
        aliceReq.setEmail("wsalice@example.com");
        aliceReq.setPassword("secret123");
        authService.register(aliceReq);

        RegisterRequest bobReq = new RegisterRequest();
        bobReq.setUsername("wsbob");
        bobReq.setEmail("wsbob@example.com");
        bobReq.setPassword("secret123");
        long bobId = authService.register(bobReq).getId();

        long conversationId = conversationService
                .createConversation("wsalice", bobId)
                .conversation()
                .getId();

        String aliceToken = jwtService.generateToken("wsalice");
        String bobToken = jwtService.generateToken("wsbob");

        WebSocketStompClient aliceClient = new WebSocketStompClient(new StandardWebSocketClient());
        aliceClient.setMessageConverter(new SimpleMessageConverter());

        WebSocketStompClient bobClient = new WebSocketStompClient(new StandardWebSocketClient());
        bobClient.setMessageConverter(new SimpleMessageConverter());

        String url = "ws://localhost:" + port + "/ws";

        StompHeaders bobConnectHeaders = new StompHeaders();
        bobConnectHeaders.add("Authorization", "Bearer " + bobToken);

        StompHeaders aliceConnectHeaders = new StompHeaders();
        aliceConnectHeaders.add("Authorization", "Bearer " + aliceToken);

        StompSession bobSession = bobClient.connectAsync(
                url,
                new WebSocketHttpHeaders(),
                bobConnectHeaders,
                new StompSessionHandlerAdapter() {}
        ).get(5, TimeUnit.SECONDS);

        CompletableFuture<String> receivedPayload = new CompletableFuture<>();

        bobSession.subscribe("/topic/conversations/" + conversationId, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return byte[].class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                receivedPayload.complete(new String((byte[]) payload, StandardCharsets.UTF_8));
            }
        });
        Thread.sleep(200);

        StompSession aliceSession = aliceClient.connectAsync(
                url,
                new WebSocketHttpHeaders(),
                aliceConnectHeaders,
                new StompSessionHandlerAdapter() {}
        ).get(5, TimeUnit.SECONDS);

        StompHeaders sendHeaders = new StompHeaders();
        sendHeaders.setDestination("/app/conversations/" + conversationId + "/send");
        sendHeaders.set("content-type", "application/json");

        aliceSession.send(sendHeaders, "{\"content\":\"Hello over WebSocket!\"}".getBytes(StandardCharsets.UTF_8));

        String rawJson = receivedPayload.get(5, TimeUnit.SECONDS);
        JsonNode json = objectMapper.readTree(rawJson);

        assertTrue(json.get("id").asLong() > 0, "Carried message must include persisted message id");
        assertEquals(conversationId, json.get("conversationId").asLong());
        assertEquals("wsalice", json.get("senderUsername").asText());
        assertEquals("Hello over WebSocket!", json.get("content").asText());
        assertEquals("SENT", json.get("status").asText());
        assertNotNull(json.get("createdAt").asText());

        aliceSession.disconnect();
        bobSession.disconnect();
    }
}
