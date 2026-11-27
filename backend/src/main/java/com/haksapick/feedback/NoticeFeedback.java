package com.haksapick.feedback;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 사용자의 맞춤 공지 피드백. 사용자 1명당 공지 1개에 하나. B가 평가 참고 자료로 읽을 수 있다. */
@Entity
@Table(name = "c_notice_feedback")
@IdClass(NoticeFeedback.Key.class)
public class NoticeFeedback {

    @Id
    @Column(name = "owner_id", nullable = false, updatable = false)
    private String ownerId;

    @Id
    @Column(name = "notice_id", nullable = false, updatable = false)
    private String noticeId;

    @Column(name = "notice_version")
    private String noticeVersion;

    @Column(name = "feedback", length = 20, nullable = false)
    private String feedback;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected NoticeFeedback() {
    }

    public NoticeFeedback(String ownerId, String noticeId, String noticeVersion, String feedback, Instant now) {
        this.ownerId = ownerId;
        this.noticeId = noticeId;
        this.noticeVersion = noticeVersion;
        this.feedback = feedback;
        this.createdAt = now;
        this.updatedAt = now;
    }

    void change(String noticeVersion, String feedback, Instant now) {
        this.noticeVersion = noticeVersion;
        this.feedback = feedback;
        this.updatedAt = now;
    }

    public String getOwnerId() { return ownerId; }
    public String getNoticeId() { return noticeId; }
    public String getNoticeVersion() { return noticeVersion; }
    public String getFeedback() { return feedback; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    /** 복합 기본키 (owner_id, notice_id). */
    public static class Key implements Serializable {
        private String ownerId;
        private String noticeId;

        public Key() {
        }

        public Key(String ownerId, String noticeId) {
            this.ownerId = ownerId;
            this.noticeId = noticeId;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && Objects.equals(ownerId, key.ownerId) && Objects.equals(noticeId, key.noticeId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(ownerId, noticeId);
        }
    }
}
