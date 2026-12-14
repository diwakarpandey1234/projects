package com.example.messengerapplication;

import com.example.messengerapplication.DTO.MessageResponse;
import com.example.messengerapplication.repository.ConversationRepository;
import com.example.messengerapplication.repository.MessageRepository;
import com.example.messengerapplication.repository.UserRepository;
import com.example.messengerapplication.security.WebSocketAuthInterceptor;
import com.example.messengerapplication.security.WebSocketAuthorizationInterceptor;
import com.example.messengerapplication.service.JwtService;
import com.example.messengerapplication.service.MessageService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class MessengerIntegrationTests {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter springSecurityFilterChain;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ConversationRepository conversationRepository;

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private MessageService messageService;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private WebSocketAuthInterceptor webSocketAuthInterceptor;

    @Autowired
    private WebSocketAuthorizationInterceptor webSocketAuthorizationInterceptor;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .addFilters(springSecurityFilterChain)
                .build();
        messageRepository.deleteAll();
        conversationRepository.deleteAll();
        userRepository.deleteAll();
    }

    private long registerUser(String username, String email, String password) throws Exception {
        String body = """
                {"username":"%s","email":"%s","password":"%s"}
                """.formatted(username, email, password);

        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("id").asLong();
    }

    private String loginUser(String username, String password) throws Exception {
        String body = """
                {"username":"%s","password":"%s"}
                """.formatted(username, password);

        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        assertTrue(json.get("expires_in").asLong() > 0);
        return json.get("token").asText();
    }

    @Test
    void healthEndpointIsPermittedWithoutAuth() throws Exception {
        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void authUserProfileSearchAndConversationsFlow() throws Exception {
        registerUser("alice", "alice@example.com", "secret123");
        long bobId = registerUser("bob", "bob@example.com", "secret123");
        registerUser("charlie", "charlie@example.com", "secret123");

        // Unknown user returns 401 rather than NullPointerException
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"unknown\",\"password\":\"secret123\"}"))
                .andExpect(status().isUnauthorized());

        // Unauthenticated profile endpoint returns 401
        mockMvc.perform(get("/api/v1/user/me"))
                .andExpect(status().isUnauthorized());

        String aliceToken = loginUser("alice", "secret123");
        String bobToken = loginUser("bob", "secret123");
        String charlieToken = loginUser("charlie", "secret123");

        // Update profile returns updated username and preserves email
        mockMvc.perform(put("/api/v1/user/me")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"aliceUpdated\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("aliceUpdated"))
                .andExpect(jsonPath("$.email").value("alice@example.com"));

        aliceToken = loginUser("aliceUpdated", "secret123");

        // User search works with default page=1 and rejects page < 1
        mockMvc.perform(get("/api/v1/user/search")
                        .param("query", "bo")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].username").value("bob"));

        mockMvc.perform(get("/api/v1/user/search")
                        .param("query", "bo")
                        .param("page", "-1")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isBadRequest());

        // Create conversation (201 then 200)
        MvcResult convRes = mockMvc.perform(post("/api/v1/conversations")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"participantUserId\":" + bobId + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        long conversationId = objectMapper.readTree(convRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/v1/conversations")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"participantUserId\":" + bobId + "}"))
                .andExpect(status().isOk());

        // Size 0 rejected cleanly with 400
        mockMvc.perform(get("/api/v1/conversations")
                        .param("size", "0")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isBadRequest());

        // REST POST message carries message id, content, and SENT status
        MvcResult postMsgRes = mockMvc.perform(post("/api/v1/conversations/" + conversationId + "/messages")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Hi Bob via REST!\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.conversationId").value(conversationId))
                .andExpect(jsonPath("$.content").value("Hi Bob via REST!"))
                .andExpect(jsonPath("$.status").value("SENT"))
                .andReturn();
        long restMsgId = objectMapper.readTree(postMsgRes.getResponse().getContentAsString()).get("id").asLong();

        // WebSocket String-overload sendMessage works for userOne as well as userTwo
        MessageResponse wsSaved = messageService.sendMessage("aliceUpdated", conversationId, "Hello Bob!");
        assertNotNull(wsSaved.getId());
        assertNotNull(wsSaved.getCreatedAt());

        // Two sequential message fetches preserve the stored createdAt timestamp
        MvcResult msgRes1 = mockMvc.perform(get("/api/v1/conversations/" + conversationId + "/messages")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].content").value("Hi Bob via REST!"))
                .andExpect(jsonPath("$.content[1].content").value("Hello Bob!"))
                .andReturn();
        Thread.sleep(25);
        MvcResult msgRes2 = mockMvc.perform(get("/api/v1/conversations/" + conversationId + "/messages")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andReturn();

        String createdAt1 = objectMapper.readTree(msgRes1.getResponse().getContentAsString())
                .get("content").get(0).get("createdAt").asText();
        String createdAt2 = objectMapper.readTree(msgRes2.getResponse().getContentAsString())
                .get("content").get(0).get("createdAt").asText();
        assertEquals(createdAt1, createdAt2);

        // Unread count endpoint returns 2 unread messages for Bob
        mockMvc.perform(get("/api/v1/conversations/" + conversationId + "/unread-count")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conversationId").value(conversationId))
                .andExpect(jsonPath("$.unreadCount").value(2));

        // Sender cannot mark own message as delivered (403)
        mockMvc.perform(patch("/api/v1/conversations/" + conversationId + "/messages/" + restMsgId + "/delivered")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isForbidden());

        // Recipient marks message as delivered -> status becomes DELIVERED, still counts as unread until READ
        mockMvc.perform(patch("/api/v1/conversations/" + conversationId + "/messages/" + restMsgId + "/delivered")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/conversations/" + conversationId + "/messages")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].status").value("DELIVERED"));

        mockMvc.perform(get("/api/v1/conversations/" + conversationId + "/unread-count")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(2));

        // Non-participant cannot mark message as read (403)
        mockMvc.perform(patch("/api/v1/conversations/" + conversationId + "/messages/" + wsSaved.getId() + "/read")
                        .header("Authorization", "Bearer " + charlieToken))
                .andExpect(status().isForbidden());

        // Missing conversation returns 404 (not 500)
        mockMvc.perform(get("/api/v1/conversations/999999/messages")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isNotFound());

        // Recipient marks both messages as read -> unread count drops to 1 then 0
        mockMvc.perform(patch("/api/v1/conversations/" + conversationId + "/messages/" + wsSaved.getId() + "/read")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READ"));

        mockMvc.perform(get("/api/v1/conversations/" + conversationId + "/unread-count")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(1));

        mockMvc.perform(patch("/api/v1/conversations/" + conversationId + "/messages/" + restMsgId + "/read")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READ"));

        mockMvc.perform(get("/api/v1/conversations/" + conversationId + "/unread-count")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(0));
    }

    @Test
    void webSocketAuthAndAuthorizationInterceptors() throws Exception {
        registerUser("alice", "alice@example.com", "secret123");
        long bobId = registerUser("bob", "bob@example.com", "secret123");
        registerUser("charlie", "charlie@example.com", "secret123");

        String aliceToken = jwtService.generateToken("alice");
        String aliceHttpToken = loginUser("alice", "secret123");

        MvcResult convRes = mockMvc.perform(post("/api/v1/conversations")
                        .header("Authorization", "Bearer " + aliceHttpToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"participantUserId\":" + bobId + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        long conversationId = objectMapper.readTree(convRes.getResponse().getContentAsString()).get("id").asLong();

        MessageChannel noopChannel = (message, timeout) -> true;

        // Valid CONNECT sets authenticated user
        StompHeaderAccessor connectAccessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        connectAccessor.addNativeHeader("Authorization", "Bearer " + aliceToken);
        connectAccessor.setLeaveMutable(true);
        Message<byte[]> connectMsg = MessageBuilder.createMessage(new byte[0], connectAccessor.getMessageHeaders());
        Message<?> authedMsg = webSocketAuthInterceptor.preSend(connectMsg, noopChannel);
        assertNotNull(StompHeaderAccessor.wrap(authedMsg).getUser());

        // Invalid CONNECT throws AccessDeniedException
        StompHeaderAccessor badConnectAccessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        Message<byte[]> badConnectMsg = MessageBuilder.createMessage(new byte[0], badConnectAccessor.getMessageHeaders());
        assertThrows(AccessDeniedException.class,
                () -> webSocketAuthInterceptor.preSend(badConnectMsg, noopChannel));

        // Participant SUBSCRIBE succeeds
        StompHeaderAccessor subOkAccessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        subOkAccessor.setDestination("/topic/conversations/" + conversationId);
        subOkAccessor.setUser(new UsernamePasswordAuthenticationToken("alice", null, Collections.emptyList()));
        assertNotNull(webSocketAuthorizationInterceptor.preSend(
                MessageBuilder.createMessage(new byte[0], subOkAccessor.getMessageHeaders()), noopChannel));

        // Non-participant SUBSCRIBE throws AccessDeniedException
        StompHeaderAccessor subDeniedAccessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        subDeniedAccessor.setDestination("/topic/conversations/" + conversationId);
        subDeniedAccessor.setUser(new UsernamePasswordAuthenticationToken("charlie", null, Collections.emptyList()));
        assertThrows(AccessDeniedException.class, () -> webSocketAuthorizationInterceptor.preSend(
                MessageBuilder.createMessage(new byte[0], subDeniedAccessor.getMessageHeaders()), noopChannel));

        // Missing conversation SUBSCRIBE throws AccessDeniedException (not NoSuchElementException)
        StompHeaderAccessor subMissingAccessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        subMissingAccessor.setDestination("/topic/conversations/999999");
        subMissingAccessor.setUser(new UsernamePasswordAuthenticationToken("alice", null, Collections.emptyList()));
        assertThrows(AccessDeniedException.class, () -> webSocketAuthorizationInterceptor.preSend(
                MessageBuilder.createMessage(new byte[0], subMissingAccessor.getMessageHeaders()), noopChannel));
    }
}
