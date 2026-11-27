package com.haksapick;

import com.haksapick.notice.NoticeResponse;
import com.haksapick.notice.RecommendationSource;
import com.haksapick.notification.NotificationRepository;
import com.haksapick.notification.NotificationService;
import com.haksapick.notification.RecommendationNotificationRequest;

import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** 맞춤 공지가 추천 자리(RecommendationSource)를 로그인한 사용자 기준으로 쓰는지 확인한다. */
@ActiveProfiles("dev")
@SpringBootTest(properties = TestDatabase.URL + "test-recommendation-source" + TestDatabase.OPTIONS)
class NoticeRecommendationSourceTest {
    static final String BASE = "/api/tools/haksapick";

    /** 호출 기록을 남기는 추천 자리. student-1에게만 공지 3760을 추천한다. */
    static class RecordingSource implements RecommendationSource {
        final List<String> currentCalls = new ArrayList<>();
        final List<String> refreshCalls = new ArrayList<>();
        boolean hasMore;

        @Override
        public RecommendationPage current(String userId, int page, int size) {
            currentCalls.add(userId + ":" + page + ":" + size);
            List<NoticeResponse> items = "student-1".equals(userId)
                    ? List.of(new NoticeResponse("3760", "진로 프로그램 안내", "학과(부)", "무역학과 공지사항",
                            "2026-11-26", "https://example.test/notice/3760", "진로 관심 조건에 해당해요.", List.of()))
                    : List.of();
            return new RecommendationPage(items, page, size, hasMore);
        }

        @Override
        public void requestRefresh(String userId) {
            refreshCalls.add(userId);
        }
    }

    @TestConfiguration
    static class Config {
        @Bean @Primary RecordingSource recordingSource() { return new RecordingSource(); }
    }

    @Autowired WebApplicationContext webContext;
    @Autowired JwtEncoder jwtEncoder;
    @Autowired RecordingSource source;
    @Autowired NotificationService notificationService;
    @Autowired NotificationRepository notifications;
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(webContext)
                .addFilters(webContext.getBean("springSecurityFilterChain", jakarta.servlet.Filter.class)).build();
        source.currentCalls.clear();
        source.refreshCalls.clear();
        source.hasMore = false;
        notifications.deleteAll();
    }

    private MockHttpServletRequestBuilder as(String user, MockHttpServletRequestBuilder request) {
        return request.header("Authorization", "Bearer " + TestTokens.token(jwtEncoder, user, ""));
    }

    @Test
    void noticesComeFromTokenUsersRecommendationsFirstPage() throws Exception {
        mvc.perform(as("student-1", get(BASE + "/me/notices")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value("3760"))
                .andExpect(jsonPath("$.data.totalCount").value(1))
                .andExpect(jsonPath("$.data.nextCursor").value(nullValue()));
        mvc.perform(as("student-2", get(BASE + "/me/notices")))
                .andExpect(jsonPath("$.data.items.length()").value(0));
        assertEquals(List.of("student-1:0:30", "student-2:0:30"), source.currentCalls);
    }

    @Test
    void hasMoreBecomesNextCursorAndCursorSelectsPage() throws Exception {
        source.hasMore = true;
        mvc.perform(as("student-1", get(BASE + "/me/notices")))
                .andExpect(jsonPath("$.data.totalCount").value(1))
                .andExpect(jsonPath("$.data.nextCursor").value("1"));
        mvc.perform(as("student-1", get(BASE + "/me/notices").param("cursor", "1")))
                .andExpect(jsonPath("$.data.nextCursor").value("2"));
        assertEquals(List.of("student-1:0:30", "student-1:1:30"), source.currentCalls);
    }

    @Test
    void invalidCursorIsRejected() throws Exception {
        mvc.perform(as("student-1", get(BASE + "/me/notices").param("cursor", "-1")))
                .andExpect(status().isBadRequest());
        mvc.perform(as("student-1", get(BASE + "/me/notices").param("cursor", "abc")))
                .andExpect(status().isBadRequest());
        assertEquals(List.of(), source.currentCalls);
    }

    @Test
    void refreshQueuesForTokenUserOnlyAndNeedsToken() throws Exception {
        mvc.perform(as("student-1", post(BASE + "/me/notices/refresh")))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.queued").value(true));
        mvc.perform(post(BASE + "/me/notices/refresh")).andExpect(status().isUnauthorized());
        assertEquals(List.of("student-1"), source.refreshCalls);
    }

    @Test
    void notificationNoticeInfoComesOnlyFromOwnRecommendations() throws Exception {
        notificationService.createFromRecommendation(new RecommendationNotificationRequest("student-1", "3760", "v1", true));
        notificationService.createFromRecommendation(new RecommendationNotificationRequest("student-2", "3760", "v1", true));
        mvc.perform(as("student-1", get(BASE + "/me/notifications")))
                .andExpect(jsonPath("$.data.items[0].notice.id").value("3760"));
        mvc.perform(as("student-2", get(BASE + "/me/notifications")))
                .andExpect(jsonPath("$.data.items[0].noticeId").value("3760"))
                .andExpect(jsonPath("$.data.items[0].notice").value(nullValue()));
    }
}
