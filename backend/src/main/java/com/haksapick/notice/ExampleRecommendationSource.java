package com.haksapick.notice;

import java.util.List;
import org.springframework.stereotype.Component;

/**
 * B 연결 전 예시 추천 공지. 사용자와 관계없이 같은 예시 두 건을 준다.
 * B 추천 코드를 연결하면 이 클래스를 B 구현으로 바꾼다.
 */
@Component
@org.springframework.context.annotation.Profile("dev & !supabase")
public class ExampleRecommendationSource implements RecommendationSource {

    private static final List<NoticeResponse> EXAMPLES = List.of(
            new NoticeResponse(
                    "notice-1",
                    "2026학년도 동계방학 국가근로장학생 신청 안내",
                    "장학",
                    "학생과",
                    "2026-11-10T09:00:00+09:00",
                    "https://plus.cnu.ac.kr/html/kr/sub05/sub05_0501.html",
                    "관심 조건 “장학금”과 관련된 공지예요.",
                    List.of("장학금", "근로")
            ),
            new NoticeResponse(
                    "notice-2",
                    "동계 계절학기 수강신청 일정 및 유의사항",
                    "학사",
                    "학사지원과",
                    "2026-11-09T14:00:00+09:00",
                    "https://plus.cnu.ac.kr/html/kr/sub05/sub05_0501.html",
                    "관심 조건 “수강신청”과 관련된 공지예요.",
                    List.of("수강신청")
            )
    );

    @Override
    public RecommendationPage current(String userId, int page, int size) {
        int from = Math.min(page * size, EXAMPLES.size());
        int to = Math.min(from + size, EXAMPLES.size());
        return new RecommendationPage(EXAMPLES.subList(from, to), page, size, to < EXAMPLES.size());
    }

    @Override
    public void requestRefresh(String userId) {
        // 예시 데이터는 다시 계산할 것이 없다.
    }
}
