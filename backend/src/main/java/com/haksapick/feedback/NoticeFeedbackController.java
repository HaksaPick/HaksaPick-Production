package com.haksapick.feedback;

import com.haksapick.auth.CurrentUser;
import com.haksapick.notice.NoticeResponse;
import com.haksapick.notice.NoticeService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** 맞춤 공지 피드백. 자기 맞춤 공지에만 남길 수 있다. */
@RestController
@RequestMapping("/api/tools/haksapick/me/notices/{noticeId}/feedback")
public class NoticeFeedbackController {

    private final NoticeFeedbackService feedback;
    private final NoticeService notices;
    private final CurrentUser currentUser;

    public NoticeFeedbackController(NoticeFeedbackService feedback, NoticeService notices, CurrentUser currentUser) {
        this.feedback = feedback;
        this.notices = notices;
        this.currentUser = currentUser;
    }

    @PutMapping
    public FeedbackResponse put(@PathVariable String noticeId, @Valid @RequestBody FeedbackRequest request) {
        String userId = currentUser.getId();
        // 공지 버전은 요청 값이 아니라 사용자 자신의 추천 공지에서 가져온다.
        NoticeResponse notice = notices.currentById(userId,noticeId).orElse(null);
        if (notice == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        NoticeFeedback saved = feedback.save(userId, noticeId, notice.noticeVersion(), request.feedback());
        return new FeedbackResponse(noticeId, saved.getFeedback());
    }

    @DeleteMapping
    public FeedbackResponse delete(@PathVariable String noticeId) {
        feedback.remove(currentUser.getId(), noticeId);
        return new FeedbackResponse(noticeId, null);
    }

    public record FeedbackRequest(@NotNull @Pattern(regexp = "helpful|not_relevant") String feedback) {
    }

    public record FeedbackResponse(String noticeId, String feedback) {
    }
}
