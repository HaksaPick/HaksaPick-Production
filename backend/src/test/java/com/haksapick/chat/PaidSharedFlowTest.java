package com.haksapick.chat;

import com.haksapick.chat.ChatContract.*;
import com.haksapick.chat.RecommendationHandoff.*;
import com.haksapick.notification.NotificationService;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.annotation.Rollback;
import org.springframework.test.context.transaction.AfterTransaction;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;

/** Explicitly paid, one real owner and one real notice; no shared queue worker. */
@EnabledIfEnvironmentVariable(named="HAKSAPICK_RUN_PAID_SHARED_SMOKE",matches="1")
@ActiveProfiles({"dev","supabase"})
@SpringBootTest(properties={"haksapick.recommendation.worker-enabled=false"})
@Transactional
@Rollback
class PaidSharedFlowTest {
    @Autowired JdbcTemplate db;
    @Autowired PreferenceService preferences;
    @Autowired ChatService chat;
    @Autowired RecommendationWorkStore jobs;
    @Autowired RecommendationExecutionService execution;
    @Autowired RecommendationResultStore results;
    @Autowired RecommendationNotificationPort notifications;
    @Autowired NotificationService notificationService;

    private final String owner="paid-smoke-"+UUID.randomUUID();
    private final String other="paid-smoke-"+UUID.randomUUID();

    @Test void liveClaudeProposalSearchRecommendationAndOwnerIsolation() {
        assertEquals("PostgreSQL",db.execute((org.springframework.jdbc.core.ConnectionCallback<String>)
            c->c.getMetaData().getDatabaseProductName()));
        assertEquals("haksapick_b",db.queryForObject("SELECT current_user",String.class));
        assertEquals(1,preferences.saveProfile(owner,0,
            new AcademicProfile(null,4,"enrolled",null,null,null)).preference_version());

        var proposal=chat.send(owner,new Message("앞으로 장학금 모집 공지를 받고 싶어. 관심 조건으로 추가해줘.",List.of()));
        assertEquals("propose",proposal.decision(),"Claude must propose the explicitly requested condition");
        assertNotNull(proposal.proposal_id());
        assertTrue(preferences.read(owner).confirmed_preferences().conditions().isEmpty());
        assertNull(preferences.activeProposal(other,proposal.proposal_id(),1));
        var confirmed=preferences.approve(owner,proposal.proposal_id());
        assertEquals(2,confirmed.preference_version());
        assertFalse(confirmed.confirmed_preferences().conditions().isEmpty());
        assertTrue(preferences.read(other).confirmed_preferences().conditions().isEmpty());

        var search=chat.send(owner,new Message("최근 장학금 공지를 찾아줘. 기존 관심 조건은 변경하지 마.",List.of()));
        assertNotNull(search.search_result(),"Claude must produce a real search plan");
        assertFalse(search.search_result().synthetic());
        assertFalse(search.search_result().items().isEmpty(),"Actual recent source data must match");
        assertEquals(2,preferences.read(owner).preference_version());

        var row=search.search_result().items().stream()
            .map(hit->jobs.current(owner,Long.parseLong(hit.notice_id())))
            .flatMap(java.util.Optional::stream).findFirst()
            .orElseThrow(()->new AssertionError("No valid live source row"));
        var source=new AuthorizedNotices(List.of(row.site_id()),List.of(row));
        var outcome=execution.execute(owner,source);
        assertEquals(1,outcome.inputCount());
        assertEquals(1,outcome.succeeded(),"One real recommendation must be analyzed successfully");
        assertEquals(0,outcome.failed());
        assertEquals(1,results.readHistory(owner,0,10).size());
        assertTrue(results.readHistory(other,0,10).isEmpty());

        var presentation=results.forC(owner,source);
        // Do not force a notification for an ineligible, expired, or uncertain real notice.
        for(var candidate:presentation.notificationCandidates()){
            assertTrue(notifications.deliver(candidate).confirmed());
            assertEquals(RecommendationNotificationPort.Status.DUPLICATE,notifications.deliver(candidate).status());
        }
        assertEquals(presentation.notificationCandidates().size(),notificationService.getNotifications(owner).size());
        assertTrue(notificationService.getNotifications(other).isEmpty());
    }

    @AfterTransaction void rollbackLeavesNoTestOwners(){
        for(String table:List.of("b_user_preference","b_pending_proposal","b_recommendation_job",
                "b_recommendation_result","b_recommendation_history","c_notice_feedback")){
            assertEquals(0L,db.queryForObject("SELECT count(*) FROM public."+table+" WHERE owner_id IN (?,?)",
                Long.class,owner,other));
        }
        assertEquals(0L,db.queryForObject("SELECT count(*) FROM public.c_notifications WHERE user_id IN (?,?)",
            Long.class,owner,other));
    }
}
