package com.example.messengerapplication.service;

import com.example.messengerapplication.DTO.AttachmentResponse;
import com.example.messengerapplication.DTO.MessageResponse;
import com.example.messengerapplication.DTO.SendMessageRequest;
import com.example.messengerapplication.DTO.UnreadCountResponse;
import com.example.messengerapplication.model.*;
import com.example.messengerapplication.repository.ConversationRepository;
import com.example.messengerapplication.repository.MessageAttachmentRepository;
import com.example.messengerapplication.repository.MessageRepository;
import com.example.messengerapplication.repository.UserRepository;
import org.jspecify.annotations.NonNull;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.List;

@Service
public class MessageService {

    private final MessageRepository messageRepository;
    private final ConversationRepository conversationRepository;
    private final UserRepository userRepository;
    private final MessageAttachmentRepository attachmentRepository;
    private final AudioStorageService audioStorageService;
    private final ImageStorageService imageStorageService;
    private final DocumentStorageService documentStorageService;


    public MessageService(
            MessageRepository messageRepository,
            ConversationRepository conversationRepository,
            UserRepository userRepository, MessageAttachmentRepository attachmentRepository, AudioStorageService audioStorageService, ImageStorageService imageStorageService, DocumentStorageService documentStorageService
    ) {
        this.messageRepository = messageRepository;
        this.conversationRepository = conversationRepository;
        this.userRepository = userRepository;
        this.attachmentRepository = attachmentRepository;
        this.audioStorageService = audioStorageService;
        this.imageStorageService = imageStorageService;
        this.documentStorageService = documentStorageService;
    }





    @Transactional
    public MessageResponse sendMessage(
            String authenticatedUsername,
            Long conversationId,
            SendMessageRequest sendMessageRequest
    ) {
        return sendMessage(authenticatedUsername, conversationId, sendMessageRequest.getContent());
    }





    @Transactional
    public MessageResponse sendMessage(
            String authenticatedUsername,
            Long conversationId,
            String content
    ) {

        System.out.println("At MessageResponseService");
        User sender = findUserOrThrow(authenticatedUsername);
        Conversation conversation = findConversationForParticipantOrThrow(conversationId, sender.getId());

        String trimmedContent = content == null ? "" : content.trim();
        if (trimmedContent.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message cannot be blank");
        }

        Message message = new Message(trimmedContent, sender, conversation);
        Message savedMessage = messageRepository.save(message);

        return toResponse(savedMessage);
    }





    @Transactional(readOnly = true)
    public Page<MessageResponse> getConversationMessages(
            String authenticatedUsername,
            Long conversationId,
            int page,
            int size
    ) {
        if (page < 0 || size < 1 || size > 50) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be non-negative and size must be between 1 and 50"
            );
        }

        User currentUser = findUserOrThrow(authenticatedUsername);
        findConversationForParticipantOrThrow(conversationId, currentUser.getId());

        var pageable = PageRequest.of(page, size, Sort.by("createdAt"));
        var messages = messageRepository.findByConversation_IdOrderByCreatedAtAsc(
                conversationId,
                pageable
        );

        return messages.map(this::toResponse);
    }


    @Transactional(readOnly = true)
    public UnreadCountResponse getUnreadCount(
            String authenticatedUsername,
            Long conversationId
    ) {
        User currentUser = findUserOrThrow(authenticatedUsername);
        findConversationForParticipantOrThrow(conversationId, currentUser.getId());

        long unreadCount = messageRepository.countByConversation_IdAndSender_IdNotAndStatusNot(
                conversationId,
                currentUser.getId(),
                MessageStatus.READ
        );

        return new UnreadCountResponse(conversationId, unreadCount);
    }


    @Transactional
    public MessageResponse markMessageAsRead(
            String authenticatedUsername,
            Long conversationId,
            Long messageId
    ) {
        User currentUser = findUserOrThrow(authenticatedUsername);
        findConversationForParticipantOrThrow(conversationId, currentUser.getId());

        Message message = messageRepository.findByIdAndConversation_Id(messageId, conversationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Message not found"));

        if (message.getSender().getId().equals(currentUser.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Sender cannot mark message as read");
        }

        if (message.getStatus() != MessageStatus.READ) {
            message.setStatus(MessageStatus.READ);
        }

        Message savedMessage = messageRepository.save(message);
        return toResponse(savedMessage);
    }




    private User findUserOrThrow(String username) {
        User user = userRepository.findByUsernameIgnoreCase(username);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found");
        }
        return user;
    }




    private @NonNull Conversation findConversationForParticipantOrThrow(Long conversationId, Long userId) {
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Conversation not found"));

        boolean isParticipant = conversation.getUserOne().getId().equals(userId)
                || conversation.getUserTwo().getId().equals(userId);
        if (!isParticipant) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not a participant in this conversation");
        }
        return conversation;
    }




    private @NonNull MessageResponse toResponse(@NonNull Message message) {


        String downloadUrl = switch (message.getMessageType()) {

            case VOICE ->
                    "/api/v1/conversations/"
                            + message.getConversation().getId()
                            + "/messages/"
                            + message.getId()
                            + "/audio";

            case IMAGE ->
                    "/api/v1/conversations/"
                            + message.getConversation().getId()
                            + "/messages/"
                            + message.getId()
                            + "/image";

            case DOCUMENT ->
                    "/api/v1/conversations/"
                            + message.getConversation().getId()
                            + "/messages/"
                            + message.getId()
                            + "/document";

            default -> null;
        };
        List<AttachmentResponse> attachments = message.getAttachments()
                .stream()
                .map(attachment -> new AttachmentResponse(
                        attachment.getId(),
                        attachment.getOriginalFilename(),
                        attachment.getContentType(),
                        attachment.getFileSizeBytes(),
                        attachment.getDurationMillis(),
//                        "/api/v1/messages/" + message.getId() + "/audio"
                        downloadUrl
                ))
                .toList();

        return new MessageResponse(
                message.getId(),
                message.getConversation().getId(),
                message.getSender().getId(),
                message.getSender().getUsername(),
                message.getContent(),
                message.getCreatedAt(),
                message.getStatus(),
                message.getMessageType(),
                attachments
        );
    }




    @Transactional
    public MessageResponse markAsDelivered(String authenticatedUsername, Long conversationId, Long messageId) {
        User currentUser = findUserOrThrow(authenticatedUsername);
        findConversationForParticipantOrThrow(conversationId, currentUser.getId());

        Message message = messageRepository.findByIdAndConversation_Id(messageId, conversationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Message not found"));

        if (message.getSender().getId().equals(currentUser.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Sender cannot mark message as delivered");
        }

        if (message.getStatus() == MessageStatus.SENT) {
            message.setStatus(MessageStatus.DELIVERED);
        }

        return toResponse(messageRepository.save(message));
    }




    public void validateConversationMember(String name, Long conversationId) {
        Conversation conversation = conversationRepository.findById(conversationId).get();
        if (!conversation.getUserOne().getUsername().equals(name) && !conversation.getUserTwo().getUsername().equals(name)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "user not belong to this converstion");

        }


    }




    public MessageResponse sendVoiceMessage(
            String authenticatedUsername,
            Long conversationId,
            MultipartFile audio,
            Long durationMillis
    ) {

        // verify duration
        if (durationMillis == null
                || durationMillis < 1 ||
                durationMillis > 120000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Audio duration must be between 1 ms and 2 minutes");
        }


        // find authenticated username
        User sender = findUserOrThrow(authenticatedUsername);

        //verify conversation membership
        Conversation conversation = findConversationForParticipantOrThrow(
                conversationId,
                sender.getId()
        );

        // store actual audio file
        StoredAudio storedAudio = audioStorageService.store(audio);

        try {
            //create message
            Message message = new Message(
                    null, sender, conversation
            );

            message.setMessageType(MessageType.VOICE);

            //create attachment metadata
            MessageAttachment attachment = new MessageAttachment();

            attachment.setStorageKey(storedAudio.storageKey());
            attachment.setOriginalFilename(storedAudio.originalFilename());
            attachment.setContentType(storedAudio.contentType());
            attachment.setFileSizeBytes(storedAudio.fileSizeBytes());
            attachment.setDurationMillis(durationMillis);

            //maintain both side of relationship
            message.addAttachment(attachment);

            // save message and attachment together

            Message savedMessage = messageRepository.saveAndFlush(message);

            //convert to response DTO
            return toResponse(savedMessage);
        } catch (RuntimeException exception) {

            //cleanup the stored file if persistence fails
            try {
                audioStorageService.delete(storedAudio.storageKey());
            } catch (RuntimeException cleanupException) {
                exception.addSuppressed(cleanupException);
            }

            throw exception;
        }
    }


    @Transactional(readOnly = true)
    public AudioDownload getVoiceAudio(
            String authenticatedUsername,
            Long messageId
    ) {

        // 1. Find authenticated user
        User currentUser = findUserOrThrow(authenticatedUsername);

        // 2. Find message
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Message not found"
                ));

        // 3. Verify conversation membership
        findConversationForParticipantOrThrow(
                message.getConversation().getId(),
                currentUser.getId()
        );

        // 4. Ensure this is a voice message
        if (message.getMessageType() != MessageType.VOICE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This message is not a voice message"
            );
        }

        // 5. Find audio attachment
        if (message.getAttachments() == null ||
                message.getAttachments().isEmpty()) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Audio attachment not found"
            );
        }

        MessageAttachment attachment = message.getAttachments().get(0);

        // 6. Load actual file
        Resource resource = audioStorageService.loadAsResource(
                attachment.getStorageKey()
        );

        // 7. Return resource and metadata
        return new AudioDownload(
                resource,
                attachment.getContentType(),
                attachment.getOriginalFilename(),
                attachment.getFileSizeBytes()
        );
    }


    @Transactional
    public MessageResponse sendImageMessage(
            String authenticatedUsername,
            Long conversationId,
            MultipartFile image
    ) throws IOException {

        User sender = findUserOrThrow(authenticatedUsername);

        Conversation conversation =
                findConversationForParticipantOrThrow(
                        conversationId,
                        sender.getId()
                );

        // Store the actual image on disk.
        StoredImage storedImage = imageStorageService.store(image);

        try {

            Message message = new Message(
                    null,
                    sender,
                    conversation
            );

            message.setMessageType(MessageType.IMAGE);

            MessageAttachment attachment = new MessageAttachment();

            attachment.setStorageKey(storedImage.storageKey());
            attachment.setOriginalFilename(storedImage.originalFilename());
            attachment.setContentType(storedImage.contentType());
            attachment.setFileSizeBytes(storedImage.fileSizeBytes());

            // Connect attachment with parent message.
            message.addAttachment(attachment);

            // Save message and attachment metadata into MySQL.
            Message savedMessage = messageRepository.saveAndFlush(message);

            return toResponse(savedMessage);

        } catch (RuntimeException exception) {

            // Compensate if database persistence fails.
            try {
                imageStorageService.delete(storedImage.storageKey());
            } catch (RuntimeException | IOException cleanupException) {
                exception.addSuppressed(cleanupException);
            }

            throw exception;
        }
    }





    @Transactional(readOnly = true)
    public ImageDownload getImage(
            String authenticatedUsername,
            Long conversationId,
            Long messageId
    ) throws IOException {

        User currentUser = findUserOrThrow(authenticatedUsername);

        Message message = messageRepository.findById(messageId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Message not found"
                        )
                );

        Long actualConversationId = message.getConversation().getId();

        if (!actualConversationId.equals(conversationId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Message not found"
            );
        }

        findConversationForParticipantOrThrow(
                conversationId,
                currentUser.getId()
        );

        if (message.getMessageType() != MessageType.IMAGE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This is not an image message"
            );
        }

        if (message.getAttachments() == null ||
                message.getAttachments().isEmpty()) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Image attachment not found"
            );
        }

        MessageAttachment attachment =
                message.getAttachments().get(0);

        Resource resource = imageStorageService.loadFileAsResource(
                attachment.getStorageKey()
        );

        return new ImageDownload(
                resource,
                attachment.getContentType(),
                attachment.getOriginalFilename(),
                attachment.getFileSizeBytes()
        );
    }






    @Transactional
    public MessageResponse sendDocumentMessage(
            String authenticatedUsername,
            Long conversationId,
            MultipartFile document
    ) {

        // Step 1: Find authenticated user
        User sender = findUserOrThrow(authenticatedUsername);

        // Step 2: Verify conversation and membership
        Conversation conversation =
                findConversationForParticipantOrThrow(
                        conversationId,
                        sender.getId()
                );

        // Step 3: Store actual document on disk
        StoredDocument storedDocument =
                documentStorageService.store(document);

        try {

            // Step 4: Create message
            Message message = new Message(
                    null,
                    sender,
                    conversation
            );

            message.setMessageType(MessageType.DOCUMENT);

            // Step 5: Create attachment metadata
            MessageAttachment attachment = new MessageAttachment();

            attachment.setStorageKey(storedDocument.storageKey());
            attachment.setOriginalFilename(
                    storedDocument.originalFilename()
            );
            attachment.setContentType(storedDocument.contentType());
            attachment.setFileSizeBytes(
                    storedDocument.fileSizeBytes()
            );

            // Step 6: Connect attachment with message
            message.addAttachment(attachment);

            // Step 7: Save message and attachment in database
            Message savedMessage =
                    messageRepository.saveAndFlush(message);

            // Step 8: Convert entity into response DTO
            return toResponse(savedMessage);

        } catch (RuntimeException exception) {

            // If database saving or response mapping fails,
            // try to delete the already-stored document.
            try {
                documentStorageService.delete(
                        storedDocument.storageKey()
                );
            } catch (RuntimeException cleanupException) {

                exception.addSuppressed(cleanupException);
            }

            throw exception;
        }
    }




    @Transactional(readOnly = true)
    public DocumentDownload getDocument(
            String authenticatedUsername,
            Long conversationId,
            Long messageId
    ) {

        // Step 1: Find authenticated user
        User currentUser = findUserOrThrow(authenticatedUsername);

        // Step 2: Find message
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Message not found"
                        )
                );

        // Step 3: Verify message belongs to requested conversation
        if (!message.getConversation().getId().equals(conversationId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Message not found in this conversation"
            );
        }

        // Step 4: Verify conversation membership
        findConversationForParticipantOrThrow(
                conversationId,
                currentUser.getId()
        );

        // Step 5: Verify message type
        if (message.getMessageType() != MessageType.DOCUMENT) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This message is not a document message"
            );
        }

        // Step 6: Check attachment exists
        if (message.getAttachments() == null ||
                message.getAttachments().isEmpty()) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Document attachment not found"
            );
        }

        // Step 7: Get attachment metadata
        MessageAttachment attachment =
                message.getAttachments().get(0);

        // Step 8: Load actual document from disk
        Resource resource =
                documentStorageService.loadAsResource(
                        attachment.getStorageKey()
                );

        // Step 9: Return document information
        return new DocumentDownload(
                resource,
                attachment.getContentType(),
                attachment.getOriginalFilename(),
                attachment.getFileSizeBytes()
        );
    }





}





