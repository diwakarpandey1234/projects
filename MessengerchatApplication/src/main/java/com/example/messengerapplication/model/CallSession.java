package com.example.messengerapplication.model;



import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "call_sessions",
        indexes = {
                @Index(
                        name = "idx_call_caller_status",
                        columnList = "caller_id,status"
                ),
                @Index(
                        name = "idx_call_receiver_status",
                        columnList = "receiver_id,status"
                ),
                @Index(
                        name = "idx_call_conversation",
                        columnList = "conversation_id"
                )
        }
)
@Getter
@Setter
public class CallSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(
            name = "call_id",
            nullable = false,
            unique = true,
            updatable = false
    )
    private String callId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id", nullable = false)
    private Conversation conversation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "caller_id", nullable = false)
    private User caller;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "receiver_id", nullable = false)
    private User receiver;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CallType callType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CallStatus status;

    private LocalDateTime startedAt;

    private LocalDateTime acceptedAt;

    private LocalDateTime endedAt;

    private Long durationSeconds;

    @PrePersist
    public void onCreate() {
        if (callId == null) {
            callId = UUID.randomUUID().toString();
        }

        if (startedAt == null) {
            startedAt = LocalDateTime.now();
        }

        if (status == null) {
            status = CallStatus.RINGING;
        }
    }

    // Generate getters and setters
}
