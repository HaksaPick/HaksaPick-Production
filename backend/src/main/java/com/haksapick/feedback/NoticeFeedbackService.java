package com.haksapick.feedback;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 맞춤 공지 피드백 저장. 저장만 하고 관심 조건을 바꾸지 않는다 (B 규칙: 피드백은 확정 설정을 바꿀 권한이 없다).
 */
@Service
public class NoticeFeedbackService {

    public static final Set<String> VALUES = Set.of("helpful", "not_relevant");

    private final NoticeFeedbackRepository repository;

    public NoticeFeedbackService(NoticeFeedbackRepository repository) {
        this.repository = repository;
    }

    /** 피드백을 저장하거나 바꾼다. */
    @Transactional
    public NoticeFeedback save(String ownerId, String noticeId, String noticeVersion, String feedback) {
        if (!VALUES.contains(feedback)) throw new IllegalArgumentException("unknown feedback");
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        NoticeFeedback saved = repository.findById(new NoticeFeedback.Key(ownerId, noticeId))
                .map(existing -> {
                    existing.change(noticeVersion, feedback, now);
                    return existing;
                })
                .orElseGet(() -> new NoticeFeedback(ownerId, noticeId, noticeVersion, feedback, now));
        return repository.save(saved);
    }

    /** 피드백을 지운다. 없었으면 아무 일도 하지 않는다. */
    @Transactional
    public void remove(String ownerId, String noticeId) {
        repository.findById(new NoticeFeedback.Key(ownerId, noticeId)).ifPresent(repository::delete);
    }

    /** 사용자의 공지별 피드백 값. */
    @Transactional(readOnly = true)
    public Map<String, String> findFor(String ownerId, Collection<String> noticeIds) {
        if (noticeIds.isEmpty()) return Map.of();
        return repository.findByOwnerIdAndNoticeIdIn(ownerId, noticeIds).stream()
                .collect(Collectors.toMap(NoticeFeedback::getNoticeId, NoticeFeedback::getFeedback));
    }
}
