package com.haksapick.chat;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ActiveProfiles("dev")
@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:test-recommendation-progress;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class RecommendationProgressHttpTest {
    @Autowired MockMvc mvc;
    @Autowired JwtEncoder encoder;
    @MockBean RecommendationProgressService progress;

    @Test void anonymousReadIsRejected() throws Exception {
        mvc.perform(get("/api/tools/haksapick/me/notices/status")).andExpect(status().isUnauthorized());
        verifyNoInteractions(progress);
    }
    @Test void authenticatedSubjectIsUsedAndClientOwnerCannotSelectAnotherUser() throws Exception {
        when(progress.read("alice")).thenReturn(new RecommendationProgress("processing",null,2,0,4,null));
        mvc.perform(get("/api/tools/haksapick/me/notices/status?owner_id=bob")
            .header("Authorization","Bearer "+token("alice")))
            .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
            .andExpect(jsonPath("$.data.state").value("processing"))
            .andExpect(jsonPath("$.data.processedCount").value(2))
            .andExpect(jsonPath("$.data.owner_id").doesNotExist());
        verify(progress).read("alice");verify(progress,never()).read("bob");
    }
    private String token(String owner) {
        var claims=JwtClaimsSet.builder().issuer("urn:haksapick:local-dev").subject(owner)
            .audience(List.of("haksapick")).issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(600)).build();
        return encoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();
    }
}
