package com.haksapick.notice;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;

/** 맞춤 공지 조회. 추천 결과는 {@link RecommendationSource}에서 받는다. */
@Service
public class NoticeService {

    public static final int PAGE_SIZE = 30;
    /** 자기 추천 공지를 찾을 때 보는 최대 수 (B size 상한). */
    static final int NOTIFICATION_LOOKUP_SIZE = 100;

    private final RecommendationSource recommendations;

    public NoticeService(RecommendationSource recommendations) {
        this.recommendations = recommendations;
    }

    /** 로그인한 사용자의 맞춤 공지 한 페이지. */
    public RecommendationSource.RecommendationPage getNotices(String userId, int page) {
        return recommendations.current(userId, page, PAGE_SIZE);
    }

    /** 사용자 자신의 현재 추천 공지(공지 ID별). 알림의 공지 정보와 피드백 대상 확인에 쓴다. */
    public Map<String, NoticeResponse> findOwnNotices(String userId) {
        Map<String, NoticeResponse> notices = new LinkedHashMap<>();
        for (NoticeResponse notice : recommendations.current(userId, 0, NOTIFICATION_LOOKUP_SIZE).items()) {
            notices.putIfAbsent(notice.id(), notice);
        }
        return notices;
    }

    public java.util.Optional<NoticeResponse> currentById(String userId,String noticeId) {
        return recommendations.currentById(userId,noticeId);
    }
    public java.util.Optional<NoticeResponse> noticeById(String userId,String noticeId) {
        return recommendations.noticeById(userId,noticeId);
    }

    /** 추천 다시 계산 요청 (서비스 진입·수동 새로고침에서만). */
    public void requestRefresh(String userId) {
        recommendations.requestRefresh(userId);
    }
}
