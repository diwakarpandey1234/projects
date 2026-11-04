package com.example.messengerapplication.model;


import ch.qos.logback.core.status.Status;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

import static java.time.LocalTime.now;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table(
        name="messages",
        indexes={
                @Index(name = "idx_message_conversation_created",
                        columnList = "conversation_id, created_at")
        }
)
public class Message {

    @Id
    @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long Id;

    @Column(nullable=false,length=1000)
    private String content;

    @ManyToOne(fetch=FetchType.LAZY,optional = false)
    @JoinColumn(name="sender_id",nullable=false)
    private User sender;

    @ManyToOne(fetch=FetchType.LAZY,optional = false)
    @JoinColumn(name="conversation_id",nullable=false)
    private Conversation conversation;

    @Column(nullable=false,updatable=false)
    private LocalDateTime createdAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable=false,updatable=false)
    private MessageStatus status;



    public Message(String content, User sender, Conversation conversation) {
        this.content = content;
        this.sender = sender;
        this.conversation=conversation;
    }
}
