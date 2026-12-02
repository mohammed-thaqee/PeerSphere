package com.peersphere.learning.question;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AnswerVoteRepository extends JpaRepository<AnswerVote, UUID> {

    Optional<AnswerVote> findByAnswerIdAndUserId(UUID answerId, UUID userId);

    @Query("""
            select v.answerId from AnswerVote v, Answer a
            where v.answerId = a.id and a.questionId = :questionId and v.userId = :userId
            """)
    List<UUID> findVotedAnswerIds(@Param("questionId") UUID questionId, @Param("userId") UUID userId);
}
