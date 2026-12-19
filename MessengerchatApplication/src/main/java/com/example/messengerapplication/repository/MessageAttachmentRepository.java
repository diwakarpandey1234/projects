package com.example.messengerapplication.repository;

import com.example.messengerapplication.model.MessageAttachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface MessageAttachmentRepository extends JpaRepository<MessageAttachment,Long> {

    Optional<MessageAttachment> findByMessageId(Long messageId);
}
