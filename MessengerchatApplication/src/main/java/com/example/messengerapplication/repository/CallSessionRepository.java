package com.example.messengerapplication.repository;



import com.example.messengerapplication.model.CallSession;
import com.example.messengerapplication.model.CallStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.Set;

public interface CallSessionRepository
        extends JpaRepository<CallSession, Long> {

    Optional<CallSession> findByCallId(String callId);

    @Query("""
        SELECT CASE WHEN COUNT(c) > 0 THEN true ELSE false END
        FROM CallSession c
        WHERE (c.caller.id = :userId OR c.receiver.id = :userId)
        AND c.status IN :statuses
    """)
    boolean existsActiveCall(
            @Param("userId") Long userId,
            @Param("statuses") Set<CallStatus> statuses
    );
}
