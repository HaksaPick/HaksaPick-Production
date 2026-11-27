package com.haksapick;

import com.haksapick.common.*;
import com.haksapick.auth.*;
import com.haksapick.notice.*;
import com.haksapick.notification.*;


import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@org.springframework.test.context.ActiveProfiles("dev")
@SpringBootTest(properties = {
        TestDatabase.URL + "test-campus-notice" + TestDatabase.OPTIONS
})
@AutoConfigureMockMvc
class NoticeControllerTest {
    @Autowired org.springframework.web.context.WebApplicationContext webContext;
    @Autowired org.springframework.security.oauth2.jwt.JwtEncoder jwtEncoder;
    @org.junit.jupiter.api.BeforeEach
    void authenticateRequests() {
        mockMvc = org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup(webContext)
            .addFilters(webContext.getBean("springSecurityFilterChain", jakarta.servlet.Filter.class))
            .defaultRequest(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/")
                .header("Authorization", "Bearer " + TestTokens.token(jwtEncoder, "student-1", ""))).build();
    }


    @Autowired
    private MockMvc mockMvc;

    @Test
    void returnsExampleNoticesAsJson() throws Exception {
        mockMvc.perform(get("/api/tools/haksapick/me/notices"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.data.items.length()").value(2))
                .andExpect(jsonPath("$.data.items[0].id").value("notice-1"))
                .andExpect(jsonPath("$.data.items[0].title")
                        .value("2026학년도 동계방학 국가근로장학생 신청 안내"))
                .andExpect(jsonPath("$.data.items[0].tags[0]").value("장학금"))
                .andExpect(jsonPath("$.data.items[1].id").value("notice-2"))
                .andExpect(jsonPath("$.data.totalCount").value(2))
                .andExpect(jsonPath("$.data.nextCursor").value(nullValue()));
    }
}
