package com.example.messengerapplication.repository;


import com.example.messengerapplication.model.Conversation;
import com.example.messengerapplication.model.MessageStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ConversationRepository  extends JpaRepository<Conversation,Long> {
    Optional<Conversation> findByUserOne_IdAndUserTwo_Id(
            Long userOneId,
            Long userTwoId
    );

    List<Conversation> findByUserOne_IdOrUserTwo_Id(
            Long userOneId,
            Long userTwoId
    );


    Page<Conversation> findByUserOne_IdOrUserTwo_Id(
            Long userOneId,
            Long userTwoId,
            Pageable pageable
    );


    @Query("""
        SELECT DISTINCT c
        FROM Conversation c
        JOIN c.participants p
        WHERE p.user.id = :userId
    """)
    Page<Conversation> findMyConversations(
            @Param("userId") Long userId,
            Pageable pageable
    );

    @Query("""
        SELECT DISTINCT c
        FROM Conversation c
        LEFT JOIN FETCH c.participants p
        LEFT JOIN FETCH p.user
        WHERE c.id = :conversationId
    """)
    Optional<Conversation> findWithParticipants(
            @Param("conversationId") Long conversationId
    );





}
