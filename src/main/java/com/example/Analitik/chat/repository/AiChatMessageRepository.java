package com.example.Analitik.chat.repository;

import com.example.Analitik.chat.entity.AiChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AiChatMessageRepository extends JpaRepository<AiChatMessage, Long> {

    List<AiChatMessage> findByConversationIdAndUser_IdOrderByCreatedAtAsc(
            String conversationId,
            Long userId
    );

    List<AiChatMessage> findByUser_IdOrderByCreatedAtDesc(Long userId);

    void deleteByConversationIdAndUser_Id(String conversationId, Long userId);
}
