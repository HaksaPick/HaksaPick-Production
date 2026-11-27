package com.haksapick.notice;

import java.util.List;

/**
 * 맞춤 공지(추천 결과)를 받아 오는 자리.
 * 지금은 {@link ExampleRecommendationSource}가 예시 공지를 준다.
 * B 추천 코드가 같은 서버에 들어오면 B의 RecommendationIntegrationService를 감싸는 구현으로 바꾼다
 * (B 문서 C_RECOMMENDATION_INTEGRATION.md 2절: current, enqueue).
 */
public interface RecommendationSource {

    /** 사용자의 현재 추천 공지 한 페이지. page는 0부터, size는 1~100. */
    RecommendationPage current(String userId, int page, int size);

    /** 추천 계산을 대기열에 올린다. 완료를 기다리지 않는다. */
    void requestRefresh(String userId);

    /** B의 CurrentPage(items, page, size, hasMore)와 같은 모양. 전체 개수는 주지 않는다. */
    record RecommendationPage(List<NoticeResponse> items, int page, int size, boolean hasMore) {
        public RecommendationPage {
            items = List.copyOf(items);
        }
    }
}
