package com.haksapick.feedback;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NoticeFeedbackRepository extends JpaRepository<NoticeFeedback, NoticeFeedback.Key> {
    List<NoticeFeedback> findByOwnerIdAndNoticeIdIn(String ownerId, Collection<String> noticeIds);
}
