package com.haksapick.notice;

import com.haksapick.auth.CurrentUser;
import com.haksapick.feedback.NoticeFeedbackService;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class NoticeController {

    private final NoticeService noticeService;
    private final CurrentUser currentUser;
    private final NoticeFeedbackService feedback;

    public NoticeController(NoticeService noticeService, CurrentUser currentUser, NoticeFeedbackService feedback) {
        this.noticeService = noticeService;
        this.currentUser = currentUser;
        this.feedback = feedback;
    }

    /**
     * 맞춤 공지. cursor는 이전 응답의 nextCursor(다음 페이지 번호)다.
     * 추천 쪽이 전체 개수를 주지 않아 totalCount는 이번 응답의 항목 수다. 더 있으면 nextCursor가 있다.
     */
    @GetMapping("/api/tools/haksapick/me/notices")
    public NoticeListResponse getNotices(@RequestParam(required = false) String cursor) {
        String userId = currentUser.getId();
        RecommendationSource.RecommendationPage page = noticeService.getNotices(userId, parseCursor(cursor));
        Map<String, String> mine = feedback.findFor(userId, page.items().stream().map(NoticeResponse::id).toList());
        List<NoticeResponse> items = page.items().stream().map(n -> n.withMyFeedback(mine.get(n.id()))).toList();
        String nextCursor = page.hasMore() ? Integer.toString(page.page() + 1) : null;
        return new NoticeListResponse(items, page.totalCount(), nextCursor);
    }

    /** 추천 다시 계산을 대기열에 올린다. 202는 등록 성공이며 계산 완료가 아니다. */
    @PostMapping("/api/tools/haksapick/me/notices/refresh")
    public ResponseEntity<RefreshResponse> refresh() {
        noticeService.requestRefresh(currentUser.getId());
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(new RefreshResponse(true));
    }

    private static int parseCursor(String cursor) {
        if (cursor == null) return 0;
        if (!cursor.matches("[0-9]{1,4}")) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid cursor");
        return Integer.parseInt(cursor);
    }

    public record NoticeListResponse(List<NoticeResponse> items, long totalCount, String nextCursor) {
    }

    public record RefreshResponse(boolean queued) {
    }
}
