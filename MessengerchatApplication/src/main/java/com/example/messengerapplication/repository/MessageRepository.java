package com.example.messengerapplication.repository;

import com.example.messengerapplication.model.Message;
import com.example.messengerapplication.model.MessageStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface MessageRepository extends JpaRepository<Message, Long> {


    Page<Message> findByConversation_IdOrderByCreatedAtAsc(
            Long conversationId,
            Pageable pageable
    );


    Optional<Message> findByIdAndConversation_Id(
            Long messageId,
            Long conversationId
    );

    long countByConversation_IdAndSender_IdNotAndStatusNot(
            Long conversationId,
            Long senderId,
            MessageStatus status
    );

}
