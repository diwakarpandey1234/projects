package com.example.messengerapplication.repository;

import com.example.messengerapplication.model.MessageAttachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MessageAttachmentRepository extends JpaRepository<MessageAttachment,Long> {

    Optional<MessageAttachment> findByMessageId(Long messageId);

    List<MessageAttachment> findByMessage_Id(Long messageId);

    Optional<MessageAttachment> findByMessage_IdAndId(
            Long messageId,
            Long attachmentId
    );
}
