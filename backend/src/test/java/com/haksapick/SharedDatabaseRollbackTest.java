package com.haksapick;

import com.haksapick.chat.ChatContract.AcademicProfile;
import com.haksapick.chat.PreferenceService;
import com.haksapick.chat.RecommendationIntegrationService;
import com.haksapick.feedback.NoticeFeedbackService;
import com.haksapick.notification.NotificationService;
import com.haksapick.notification.RecommendationNotificationRequest;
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

@EnabledIfEnvironmentVariable(named="HAKSAPICK_RUN_SHARED_DB_SMOKE",matches="1")
@ActiveProfiles({"dev","supabase"})
@SpringBootTest(properties={"haksapick.recommendation.worker-enabled=false"})
@Transactional
@Rollback
class SharedDatabaseRollbackTest {
    @Autowired JdbcTemplate db;
    @Autowired PreferenceService preferences;
    @Autowired RecommendationIntegrationService recommendations;
    @Autowired NotificationService notifications;
    @Autowired NoticeFeedbackService feedback;
    private final String owner="integration-smoke-"+UUID.randomUUID();

    @Test void sameConnectionReadsAAndWritesBandCWithoutPaidCalls(){
        assertEquals("PostgreSQL", db.execute((org.springframework.jdbc.core.ConnectionCallback<String>) c ->
            c.getMetaData().getDatabaseProductName()));
        assertEquals("haksapick_b",db.queryForObject("SELECT current_user",String.class),
            "Shared DB smoke must use the restricted application role, never admin.");
        var source=db.queryForMap("""
            SELECT n.notice_id,n.content_hash FROM public.notices n JOIN public.sites s ON s.site_id=n.site_id
            WHERE s.is_active AND n.content_hash IS NOT NULL ORDER BY n.notice_id DESC LIMIT 1
            """);
        String notice=source.get("notice_id").toString(),version=source.get("content_hash").toString();
        assertEquals(1,preferences.saveProfile(owner,0,new AcademicProfile(null,4,"enrolled",null,null,null)).preference_version());
        assertEquals(4,preferences.read(owner).academic_profile().year());
        assertEquals(0,recommendations.current(owner,0,30).totalCount());
        recommendations.enqueue(owner);
        var request=new RecommendationNotificationRequest(owner,notice,version,true,"rollback smoke");
        var first=notifications.createFromRecommendation(request);
        assertEquals(NotificationService.CreationStatus.CREATED,first.status());
        assertEquals(NotificationService.CreationStatus.DUPLICATE,notifications.createFromRecommendation(request).status());
        assertTrue(notifications.markRead(owner,first.notificationId()).isPresent());
        assertEquals("helpful",feedback.save(owner,notice,version,"helpful").getFeedback());
        feedback.remove(owner,notice);
        assertTrue(feedback.findFor(owner,java.util.List.of(notice)).isEmpty());
    }
    @AfterTransaction void noSyntheticDataRemains(){
        for(String table:java.util.List.of("b_user_preference","b_recommendation_job","c_notice_feedback")){
            assertEquals(0L,db.queryForObject("SELECT count(*) FROM public."+table+" WHERE owner_id=?",Long.class,owner));
        }
        assertEquals(0L,db.queryForObject("SELECT count(*) FROM public.c_notifications WHERE user_id=?",Long.class,owner));
    }
}
