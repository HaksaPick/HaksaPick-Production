-- 공지·알림(C) 표. 공용 Supabase에서 다른 파트 표와 구분하려고 c_를 붙인다.
CREATE TABLE IF NOT EXISTS c_notifications (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    user_id VARCHAR(255) NOT NULL,
    notice_id VARCHAR(255) NOT NULL,
    notice_version VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    read_at TIMESTAMP,
    reason VARCHAR(2000),
    CONSTRAINT uq_c_notifications_user_notice_version
        UNIQUE (user_id, notice_id, notice_version)
);

CREATE TABLE IF NOT EXISTS c_guest_sessions (
    token_hash VARCHAR(64) NOT NULL PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    csrf_token VARCHAR(43) NOT NULL,
    expires_at TIMESTAMP NOT NULL
);

-- 맞춤 공지 피드백. 사용자 1명당 공지 1개에 하나. 관심 조건을 바꾸지 않고 저장만 한다.
CREATE TABLE IF NOT EXISTS c_notice_feedback (
    owner_id VARCHAR(255) NOT NULL,
    notice_id VARCHAR(255) NOT NULL,
    notice_version VARCHAR(255),
    feedback VARCHAR(20) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    PRIMARY KEY (owner_id, notice_id),
    CONSTRAINT ck_c_notice_feedback_value CHECK (feedback IN ('helpful', 'not_relevant'))
);

-- Personalization tables for local H2 initialization; shared PostgreSQL is provisioned separately.
CREATE TABLE IF NOT EXISTS b_user_preference (
 owner_id varchar(255) PRIMARY KEY, lock_version bigint,
 state_version bigint NOT NULL CHECK(state_version>=0), conditions_json text NOT NULL
);
CREATE TABLE IF NOT EXISTS b_pending_proposal (
 id varchar(64) PRIMARY KEY, owner_id varchar(255) NOT NULL,
 base_version bigint NOT NULL CHECK(base_version>=0), operations_json text NOT NULL,
 status varchar(20) NOT NULL CHECK(status IN ('PENDING','APPLIED','CANCELLED')),
 expires_at TIMESTAMP WITH TIME ZONE NOT NULL, lock_version bigint
);
CREATE INDEX IF NOT EXISTS idx_b_proposal_owner ON public.b_pending_proposal(owner_id);
CREATE TABLE IF NOT EXISTS b_recommendation_result (
 id varchar(64) PRIMARY KEY, owner_id varchar(255) NOT NULL, notice_id varchar(20) NOT NULL,
 notice_version varchar(64) NOT NULL, content_sha256 varchar(64) NOT NULL,
 site_id varchar(128) NOT NULL, posted_at varchar(10) NOT NULL,
 preference_version bigint NOT NULL CHECK(preference_version>=0),
 evaluated_at TIMESTAMP WITH TIME ZONE NOT NULL,
 bucket varchar(20) NOT NULL CHECK(bucket IN ('recommend','review','ineligible','past','excluded','not_relevant','analysis_error')),
 reason varchar(600) NOT NULL, reason_codes varchar(600) NOT NULL,
 deadline_kind varchar(20) NOT NULL CHECK(deadline_kind IN ('specified','open_ended','not_applicable','unknown')),
 deadline_date varchar(10), deadline_time varchar(5), lock_version bigint,
 policy_revision varchar(128), origin varchar(16) NOT NULL DEFAULT 'core' CHECK(origin IN ('core','demo'))
);
CREATE INDEX IF NOT EXISTS idx_b_rec_owner_version ON public.b_recommendation_result(owner_id,preference_version);
CREATE TABLE IF NOT EXISTS b_recommendation_history (
 id varchar(64) PRIMARY KEY, run_id varchar(36) NOT NULL, result_id varchar(64) NOT NULL,
 owner_id varchar(255) NOT NULL, notice_id varchar(20) NOT NULL,
 notice_version varchar(64) NOT NULL, content_sha256 varchar(64) NOT NULL,
 site_id varchar(128) NOT NULL, posted_at varchar(10) NOT NULL, title varchar(500) NOT NULL,
 source_url varchar(2000) NOT NULL, preference_version bigint NOT NULL CHECK(preference_version>=0),
 evaluated_at TIMESTAMP WITH TIME ZONE NOT NULL,
 bucket varchar(20) NOT NULL CHECK(bucket IN ('recommend','review','ineligible','past','excluded','not_relevant','analysis_error')),
 reason varchar(600) NOT NULL, reason_codes varchar(600) NOT NULL,
 deadline_kind varchar(20) NOT NULL CHECK(deadline_kind IN ('specified','open_ended','not_applicable','unknown')),
 deadline_date varchar(10), deadline_time varchar(5), decision_details_json text,
 origin varchar(16) NOT NULL CHECK(origin IN ('core','demo')), policy_revision varchar(128),
 CONSTRAINT uq_b_history_run_notice UNIQUE(run_id,notice_id)
);
CREATE INDEX IF NOT EXISTS idx_b_history_owner_time ON public.b_recommendation_history(owner_id,evaluated_at,id);
CREATE TABLE IF NOT EXISTS b_notice_analysis (
 id varchar(64) PRIMARY KEY, notice_id varchar(20) NOT NULL,
 analysis_revision varchar(256) NOT NULL, analysis_json text NOT NULL,
 updated_at TIMESTAMP WITH TIME ZONE NOT NULL, lock_version bigint
);
