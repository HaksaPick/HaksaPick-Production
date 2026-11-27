-- Shared PostgreSQL: C service tables and limited server-only grants.
-- Does not touch A notices/sites or existing B tables.
-- Execute with the database administrator, not the application account.
BEGIN;
-- 공지·알림(C) 표. 공용 Supabase에서 다른 파트 표와 구분하려고 c_를 붙인다.
CREATE TABLE IF NOT EXISTS public.c_notifications (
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

CREATE TABLE IF NOT EXISTS public.c_guest_sessions (
    token_hash VARCHAR(64) NOT NULL PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    csrf_token VARCHAR(43) NOT NULL,
    expires_at TIMESTAMP NOT NULL
);

-- 맞춤 공지 피드백. 사용자 1명당 공지 1개에 하나. 관심 조건을 바꾸지 않고 저장만 한다.
CREATE TABLE IF NOT EXISTS public.c_notice_feedback (
    owner_id VARCHAR(255) NOT NULL,
    notice_id VARCHAR(255) NOT NULL,
    notice_version VARCHAR(255),
    feedback VARCHAR(20) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    PRIMARY KEY (owner_id, notice_id),
    CONSTRAINT ck_c_notice_feedback_value CHECK (feedback IN ('helpful', 'not_relevant'))
);


ALTER TABLE public.c_notifications ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.c_guest_sessions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.c_notice_feedback ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON public.c_notifications, public.c_guest_sessions, public.c_notice_feedback FROM PUBLIC, anon, authenticated, service_role;
GRANT SELECT, INSERT, UPDATE ON public.c_notifications TO haksapick_b;
GRANT SELECT, INSERT ON public.c_guest_sessions TO haksapick_b;
GRANT SELECT, INSERT, UPDATE, DELETE ON public.c_notice_feedback TO haksapick_b;

-- The backend alone uses this role; row ownership is checked against the verified JWT subject.
DO $$
DECLARE t text;
BEGIN
  FOREACH t IN ARRAY ARRAY['c_notifications','c_guest_sessions','c_notice_feedback'] LOOP
    IF NOT EXISTS (SELECT 1 FROM pg_policies WHERE schemaname='public' AND tablename=t AND policyname='haksapick_backend_access') THEN
      EXECUTE format('CREATE POLICY haksapick_backend_access ON public.%I FOR ALL TO haksapick_b USING (true) WITH CHECK (true)',t);
    END IF;
  END LOOP;
END $$;
COMMIT;
