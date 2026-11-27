package com.haksapick;

import com.haksapick.feedback.NoticeFeedback;
import com.haksapick.feedback.NoticeFeedbackRepository;
import com.haksapick.notice.NoticeResponse;
import com.haksapick.notice.RecommendationSource;

import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** 맞춤 공지 피드백: 자기 추천 공지에만, 한 공지에 하나, 저장만 한다. */
@ActiveProfiles("dev")
@SpringBootTest(properties = TestDatabase.URL + "test-notice-feedback" + TestDatabase.OPTIONS)
class NoticeFeedbackTest {
    static final String BASE = "/api/tools/haksapick/me/notices";

    /** student-1에게만 공지 3760(버전 hash-1)을 추천한다. */
    static class OneNoticeSource implements RecommendationSource {
        @Override
        public RecommendationPage current(String userId, int page, int size) {
            List<NoticeResponse> items = "student-1".equals(userId)
                    ? List.of(new NoticeResponse("3760", "진로 프로그램 안내", "학과(부)", "무역학과 공지사항",
                            "2026-11-26", "https://example.test/notice/3760", "진로 관심 조건에 해당해요.", List.of(),
                            "hash-1", null))
                    : List.of();
            return new RecommendationPage(items, page, size, false);
        }

        @Override
        public void requestRefresh(String userId) {
        }
    }

    @TestConfiguration
    static class Config {
        @Bean @Primary OneNoticeSource oneNoticeSource() { return new OneNoticeSource(); }
    }

    @Autowired WebApplicationContext webContext;
    @Autowired JwtEncoder jwtEncoder;
    @Autowired NoticeFeedbackRepository repository;
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(webContext)
                .addFilters(webContext.getBean("springSecurityFilterChain", jakarta.servlet.Filter.class)).build();
        repository.deleteAll();
    }

    private MockHttpServletRequestBuilder as(String user, MockHttpServletRequestBuilder request) {
        return request.header("Authorization", "Bearer " + TestTokens.token(jwtEncoder, user, ""));
    }

    private MockHttpServletRequestBuilder send(String user, String noticeId, String body) {
        return as(user, put(BASE + "/" + noticeId + "/feedback").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void savesChangesAndShowsOwnFeedbackInList() throws Exception {
        mvc.perform(send("student-1", "3760", "{\"feedback\":\"helpful\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.feedback").value("helpful"));
        mvc.perform(as("student-1", get(BASE)))
                .andExpect(jsonPath("$.data.items[0].myFeedback").value("helpful"))
                .andExpect(jsonPath("$.data.items[0].noticeVersion").value("hash-1"));

        mvc.perform(send("student-1", "3760", "{\"feedback\":\"not_relevant\"}")).andExpect(status().isOk());
        assertEquals(1, repository.count());
        NoticeFeedback saved = repository.findAll().get(0);
        assertEquals("student-1", saved.getOwnerId());
        assertEquals("not_relevant", saved.getFeedback());
        assertEquals("hash-1", saved.getNoticeVersion());
        assertTrue(!saved.getUpdatedAt().isBefore(saved.getCreatedAt()));
        // "관련 없어요"를 눌러도 목록에서 숨기지 않는다.
        mvc.perform(as("student-1", get(BASE))).andExpect(jsonPath("$.data.items.length()").value(1));
    }

    @Test
    void deleteRemovesFeedbackAndIsSafeToRepeat() throws Exception {
        mvc.perform(send("student-1", "3760", "{\"feedback\":\"helpful\"}")).andExpect(status().isOk());
        mvc.perform(as("student-1", delete(BASE + "/3760/feedback")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.feedback").value(nullValue()));
        mvc.perform(as("student-1", delete(BASE + "/3760/feedback"))).andExpect(status().isOk());
        assertEquals(0, repository.count());
        mvc.perform(as("student-1", get(BASE))).andExpect(jsonPath("$.data.items[0].myFeedback").value(nullValue()));
    }

    @Test
    void onlyOwnRecommendedNoticesAndKnownValuesAreAccepted() throws Exception {
        mvc.perform(send("student-2", "3760", "{\"feedback\":\"helpful\"}")).andExpect(status().isNotFound());
        mvc.perform(send("student-1", "9999", "{\"feedback\":\"helpful\"}")).andExpect(status().isNotFound());
        mvc.perform(send("student-1", "3760", "{\"feedback\":\"love\"}")).andExpect(status().isBadRequest());
        mvc.perform(send("student-1", "3760", "{}")).andExpect(status().isBadRequest());
        mvc.perform(put(BASE + "/3760/feedback").contentType(MediaType.APPLICATION_JSON).content("{\"feedback\":\"helpful\"}"))
                .andExpect(status().isUnauthorized());
        assertEquals(0, repository.count());
    }

    @Test
    void anotherUsersFeedbackIsNotShown() throws Exception {
        repository.save(new NoticeFeedback("student-2", "3760", "hash-1", "helpful", java.time.Instant.now()));
        mvc.perform(as("student-1", get(BASE))).andExpect(jsonPath("$.data.items[0].myFeedback").value(nullValue()));
    }
}
