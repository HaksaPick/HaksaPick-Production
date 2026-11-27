package com.haksapick;

import com.haksapick.chat.ChatContract.*;
import com.haksapick.chat.CoreInterpreter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import java.util.List;
import java.util.UUID;

@ActiveProfiles("dev")
@SpringBootTest(properties=TestDatabase.URL+"integrated-chat"+TestDatabase.OPTIONS)
@AutoConfigureMockMvc
class IntegratedChatHttpTest {
    @Autowired MockMvc mvc;
    @Autowired JwtEncoder encoder;
    @MockBean CoreInterpreter core;
    static final String BASE="/api/tools/haksapick";
    MockHttpServletRequestBuilder as(String owner,MockHttpServletRequestBuilder req) {
        return req.header("Authorization","Bearer "+TestTokens.token(encoder,owner,""));
    }
    @Test void sharedIdentityProfileAndCoreRequest() throws Exception {
        String alice=UUID.randomUUID().toString(),bob=UUID.randomUUID().toString();
        mvc.perform(get(BASE+"/preferences")).andExpect(status().isUnauthorized());
        mvc.perform(as(alice,get(BASE+"/preferences"))).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.preference_version").value(0));
        mvc.perform(as(alice,post(BASE+"/preferences/profile").contentType("application/json")
            .content("{\"preference_version\":0,\"academic_profile\":{\"year\":4,\"enrollment_status\":\"enrolled\"}}")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.academic_profile.year").value(4));
        mvc.perform(as(bob,get(BASE+"/preferences"))).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.preference_version").value(0));
        mvc.perform(as(alice,post(BASE+"/preferences/profile").contentType("application/json")
            .content("{\"preference_version\":0,\"academic_profile\":{}}")))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.payload.code").value("CONFLICT"));
        when(core.interpret(any())).thenReturn(new CoreReply("no_change","안내",List.of(),null,"trace"));
        mvc.perform(as(alice,post(BASE+"/chat").contentType("application/json")
            .content("{\"message\":\"안녕\",\"recent_history\":[]}")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.decision").value("no_change"));
        verify(core).interpret(argThat(r->r.academic_profile()!=null && r.academic_profile().year()==4));
    }
    @Test void ordinaryUserAndNotificationScopeCannotSubmitCrawlerEvent() throws Exception {
        for(String scope:List.of("","notice:notify")){
            mvc.perform(post(BASE+"/internal/recommendations/notices-changed").contentType("application/json")
                .content("{\"notice_ids\":[1]}")
                .header("Authorization","Bearer "+TestTokens.token(encoder,"test-crawler",scope)))
                .andExpect(status().isForbidden());
        }
    }
}
