package com.haksapick.chat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;

/** Synthetic VALUES only: no source/production rows are changed, no LLM calls. */
@EnabledIfEnvironmentVariable(named="HAKSAPICK_RUN_SHARED_DB_SMOKE",matches="1")
@ActiveProfiles({"dev","supabase"})
@SpringBootTest(properties={"haksapick.recommendation.worker-enabled=false"})
@Transactional(readOnly=true)
class RecommendationCrosspostPostgresTest {
    @Autowired JdbcTemplate db;
    private static final String TITLE="대전교육서포터즈단 대학생(겨울방학) 재능기부(봉사활동) 희망자 모집 안내";
    private static final String INTRO="대전광역시에서 운영하는 교육기부 공동체인「대전교육서포터즈단」에서 대학생 재능기부(봉사활동) 사업을 추진";
    private static final String DETAILS="""
        가. 모집대상: 대전ㆍ충청권 소재 대학교 대학생(재학생, 휴학생)
        나. 활동기간: 2027. 1.~ 2월말까지(학교 겨울방학 중)
        다. 활동분야: 캠프, 학습지도, 도서관, 행정, 교무, 보건, 급식지원 업무 등
        라. 신청방법: 2026. 12. 8.(화)까지 이메일(volunteer@korea.kr) 직접 신청(붙임1 참고)
        """.strip();
    private String key(String title,String body,String day) {
        return db.queryForObject("SELECT "+RecommendationCrosspost.key("n")+
            " FROM (VALUES (CAST(? AS text),CAST(? AS text),CAST(? AS date))) n(title,body,posted_at)",
            String.class,title,body,day);
    }
    @Test void recognizedCopiesMatchButChangedConditionsAndDatesDoNot() {
        String a=INTRO+"하여 안내드립니다.\n"+DETAILS+
            "\n붙임 1. 2026학년도 겨울방학 대학생 재능기부(봉사활동) 안내문 1부."+
            "\n2. 2026학년도 겨울방학 대학생 재능기부(봉사활동) 신청 대상학교 현황 1부.";
        String b=INTRO+"하니, 관심있는 학생들의 참여 바랍니다.\n"+
            DETAILS.replace("가. ","1. ").replace("나. ","2. ").replace("다. ","3. ").replace("라. ","4. ");
        String day="2026-11-27", k=key(TITLE,a,day);
        assertEquals(k,key("[기타] "+TITLE,b,day));
        assertNotEquals(k,key(TITLE,b.replace("재학생, 휴학생","재학생"),day));
        assertNotEquals(k,key(TITLE,b.replace("12. 8.","12. 9."),day));
        assertNotEquals(k,key(TITLE,b+"\n추가 자격: 3학년 이상",day));
        assertEquals(k,key(TITLE,b,"2026-11-28")); // same explicit application/activity dates
        assertEquals(key("일반 공지","본문","2026-11-27"),key("[공지] 일반 공지","본문","2026-11-27"));
        assertNotEquals(key("일반 공지","본문","2026-11-27"),key("일반 공지","다른 본문","2026-11-27"));
        assertNotEquals(key("일반 공지","본문","2026-11-27"),key("일반 공지","본문","2026-11-28"));
    }
}
