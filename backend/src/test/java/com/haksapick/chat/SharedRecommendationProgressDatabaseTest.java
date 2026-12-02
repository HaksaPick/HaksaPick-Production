package com.haksapick.chat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.Rollback;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.transaction.AfterTransaction;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;

/** The actual restricted application role, synthetic rows only, always rolled back; no Core calls. */
@EnabledIfEnvironmentVariable(named="HAKSAPICK_RUN_SHARED_DB_SMOKE",matches="1")
@ActiveProfiles({"dev","supabase"})
@SpringBootTest(properties="haksapick.recommendation.worker-enabled=false")
@Transactional
@Rollback
class SharedRecommendationProgressDatabaseTest {
    @Autowired JdbcTemplate db;
    @Autowired PreferenceService preferences;
    @Autowired RecommendationWorkStore jobs;
    @Autowired RecommendationProgressService progress;
    @Autowired PreferenceRepository preferenceRecords;
    @Autowired RecommendationResultStore results;
    private final String owner="progress-smoke-"+UUID.randomUUID();
    private final String otherOwner="progress-smoke-"+UUID.randomUUID();

    @Test void interestRetrievalReachesOlderAiInternNoticeBeforeSpendingTheDailyAnalysisCap() {
        var conditions="[{\"condition_id\":\"interest\",\"scope\":\"notices\",\"polarity\":\"include\",\"strength\":\"preferred\",\"text\":\"AI 또는 인공지능 관련 인턴십 모집\"}]";
        preferenceRecords.saveAndFlush(new PreferenceState(owner,1,conditions));
        var rows=jobs.pending(owner,1,"priority-test",90,false);
        assertTrue(rows.stream().anyMatch(row->row.title().toLowerCase().contains("ai")
            && row.title().contains("인턴")),"Known public AI internship must reach the bounded ranking page");
        assertTrue(rows.size()<=30);
    }

    @Test void legacyUnmatchedInterestCannotAppearOrBeDeliveredButMatchedInterestRemains() {
        var conditions="[{\"condition_id\":\"interest\",\"scope\":\"notices\",\"polarity\":\"include\",\"strength\":\"preferred\",\"text\":\"AI 인턴\"}]";
        preferenceRecords.saveAndFlush(new PreferenceState(owner,1,conditions));
        var snapshot=preferences.read(owner);
        var row=jobs.pending(owner,1,"legacy-guard-test",90,false).get(0);
        var now=java.time.Instant.now();
        for (var match:java.util.List.of("not_matched","matched")) {
            var item=new RecommendationHandoff.Item(row,1,now,"recommend","legacy fixture",
                java.util.List.of("relevant_and_no_known_blocker"),"open_ended",null,null,
                new RecommendationHandoff.DecisionDetails("medium","not_applicable","open",
                    java.util.List.of(new RecommendationHandoff.ConditionMatch("interest",match))));
            results.save(owner,snapshot,new RecommendationHandoff.CheckedBatch(
                new RecommendationHandoff.Execution("complete",1,1,0),java.util.List.of(item),java.util.List.of()),
                java.util.UUID.randomUUID().toString(),null);
            assertEquals(match.equals("matched")?1:0,jobs.cards(owner,"2026-11-28-v2",10,0).size());
            assertEquals(match.equals("matched")?1:0,results.forC(owner,
                new RecommendationHandoff.AuthorizedNotices(java.util.List.of(row.site_id()),java.util.List.of(row))).notificationCandidates().size());
            now=now.plusMillis(1);
        }
    }

    @Test void serviceQueueAcceptsTwoNewUsersWithoutChangingServerOwnerAndKeepsProfilesSeparate() {
        assertFalse(jobs.scoped());
        assertTrue(jobs.acceptsOwner(owner));assertTrue(jobs.acceptsOwner(otherOwner));
        preferences.saveProfile(owner,0,new ChatContract.AcademicProfile(null,3,"enrolled",null,null,null));
        preferences.saveProfile(otherOwner,0,new ChatContract.AcademicProfile(null,4,"enrolled",null,null,null));
        assertTrue(jobs.enqueue(owner));assertTrue(jobs.enqueue(otherOwner));
        assertEquals(3,preferences.read(owner).academic_profile().year());
        assertEquals(4,preferences.read(otherOwner).academic_profile().year());
        // Prioritize only these rolled-back synthetic jobs. Never claim another user's job.
        assertEquals(2,db.update("UPDATE public.b_recommendation_job SET available_at=TIMESTAMP '0001-01-01' WHERE owner_id IN (?,?)",owner,otherOwner));
        var first=jobs.claim(100).orElseThrow(()->new AssertionError("Shared worker must be idle for rollback smoke"));
        assertTrue(first.owner().equals(owner)||first.owner().equals(otherOwner),"Only synthetic owners may be claimed");
        jobs.finish(first,false,null,0);
        var second=jobs.claim(100).orElseThrow();
        assertTrue(second.owner().equals(owner)||second.owner().equals(otherOwner),"Only synthetic owners may be claimed");
        assertNotEquals(first.owner(),second.owner());
        jobs.finish(second,false,null,0);
        assertTrue(jobs.progress(owner,1,"2026-11-28-v2").completed());
        assertTrue(jobs.progress(otherOwner,1,"2026-11-28-v2").completed());
    }

    @Test void restrictedRoleCanReadJobAndCurrentVersionCountsWithoutTouchingOtherUsers() {
        assertEquals("haksapick_b",db.queryForObject("SELECT current_user",String.class));
        var snapshot=preferences.saveProfile(owner,0,new ChatContract.AcademicProfile(null,4,"enrolled",null,null,null));
        assertTrue(jobs.enqueue(owner));
        var row=jobs.progress(owner,snapshot.preference_version(),"2026-11-28-v2");
        assertNotNull(row);
        assertFalse(row.completed());assertFalse(row.processing());
        assertEquals(0,row.processed());assertEquals(0,row.failed());
        assertNull(jobs.progress("missing-"+owner,snapshot.preference_version(),"2026-11-28-v2"));
        assertEquals("no_conditions",progress.read(owner).reason());
        assertEquals(0L,db.queryForObject("SELECT count(*) FROM public.b_recommendation_result WHERE owner_id=?",Long.class,owner));
    }

    @AfterTransaction void syntheticRowsDoNotRemain() {
        for (String testOwner:java.util.List.of(owner,otherOwner)) {
            assertEquals(0L,db.queryForObject("SELECT count(*) FROM public.b_user_preference WHERE owner_id=?",Long.class,testOwner));
            assertEquals(0L,db.queryForObject("SELECT count(*) FROM public.b_recommendation_job WHERE owner_id=?",Long.class,testOwner));
        }
    }
}
