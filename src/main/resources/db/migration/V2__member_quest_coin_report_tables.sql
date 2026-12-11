-- W03-2-1: 시스템 설계 명세 v0.1.9 5절(ERD·데이터 정의) 기준으로 회원·퀘스트·코인·레포트 구조 추가

-- ── MEMBER: 이메일 가입·코인 잔액·동의 시각 ──
ALTER TABLE member
    ADD COLUMN email             VARCHAR(255),
    ADD COLUMN password_hash     VARCHAR(100),
    ADD COLUMN email_verified_at TIMESTAMP,
    ADD COLUMN coin_balance      INT       NOT NULL DEFAULT 0,
    ADD COLUMN terms_agreed_at   TIMESTAMP NOT NULL DEFAULT now(),
    ADD COLUMN ai_consented_at   TIMESTAMP;
-- 기존 샘플 회원만 기본값으로 채우고, 이후 가입 코드는 동의 시각을 직접 넣어야 함
ALTER TABLE member ALTER COLUMN terms_agreed_at DROP DEFAULT;

ALTER TABLE member
    ADD CONSTRAINT member_coin_balance_nonneg CHECK (coin_balance >= 0),
    ADD CONSTRAINT member_name_not_blank CHECK (btrim(name) <> ''),
    -- 이메일 가입자만 이메일과 비밀번호를 함께 가짐. 소셜 가입자는 둘 다 비어 있음
    ADD CONSTRAINT member_email_password_pair CHECK ((email IS NULL) = (password_hash IS NULL)),
    ADD CONSTRAINT member_email_verified_needs_email CHECK (email_verified_at IS NULL OR email IS NOT NULL);
-- 대소문자만 다른 이메일도 같은 이메일로 봄. 이메일이 없는 소셜 회원은 여러 명이어도 됨
CREATE UNIQUE INDEX member_email_lower_uk ON member (lower(email));

-- ── SOCIAL_ACCOUNT: 소셜 계정 식별 ──
CREATE TABLE social_account (
    id               BIGSERIAL PRIMARY KEY,
    member_id        BIGINT       NOT NULL REFERENCES member (id) ON DELETE CASCADE,
    provider         VARCHAR(10)  NOT NULL CHECK (provider IN ('KAKAO', 'NAVER', 'GOOGLE')),
    provider_user_id VARCHAR(100) NOT NULL,
    CONSTRAINT social_account_provider_user_uk UNIQUE (provider, provider_user_id)
);
CREATE INDEX social_account_member_idx ON social_account (member_id);

-- ── RATING: 평가값 변경 시각, 탈퇴 시 함께 삭제 ──
ALTER TABLE rating ADD COLUMN rated_at TIMESTAMP;
UPDATE rating SET rated_at = updated_at WHERE rating IS NOT NULL;
ALTER TABLE rating DROP CONSTRAINT rating_member_id_fkey;
ALTER TABLE rating ADD CONSTRAINT rating_member_id_fkey
    FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE;

-- ── DAILY_QUEST: 하루에 카테고리당 퀘스트 1개 (평가 초기화로 소프트 삭제한 건은 제외) ──
CREATE TABLE daily_quest (
    id           BIGSERIAL PRIMARY KEY,
    member_id    BIGINT      NOT NULL REFERENCES member (id) ON DELETE CASCADE,
    quest_date   DATE        NOT NULL,
    category_id  BIGINT      NOT NULL REFERENCES category (id),
    item_id      BIGINT      NOT NULL REFERENCES item (id),
    mode         VARCHAR(10) NOT NULL DEFAULT 'NORMAL' CHECK (mode IN ('NORMAL', 'RETRY')),
    status       VARCHAR(10) NOT NULL DEFAULT 'ASSIGNED' CHECK (status IN ('ASSIGNED', 'COMPLETED')),
    completed_at TIMESTAMP,
    deleted_at   TIMESTAMP,
    created_at   TIMESTAMP   NOT NULL DEFAULT now(),
    CONSTRAINT daily_quest_completed_pair CHECK ((status = 'COMPLETED') = (completed_at IS NOT NULL))
);
CREATE UNIQUE INDEX daily_quest_one_per_category_uk
    ON daily_quest (member_id, quest_date, category_id) WHERE deleted_at IS NULL;

-- ── COIN_LEDGER: 지급·사용·반환 원장. 같은 키는 한 번만 기록 ──
CREATE TABLE coin_ledger (
    id              BIGSERIAL PRIMARY KEY,
    member_id       BIGINT       NOT NULL REFERENCES member (id) ON DELETE CASCADE,
    amount          INT          NOT NULL CHECK (amount <> 0),
    reason          VARCHAR(20)  NOT NULL
        CHECK (reason IN ('SIGNUP_BONUS', 'QUEST_REWARD', 'REPORT_USE', 'REPORT_REFUND')),
    ref_type        VARCHAR(20),
    ref_id          BIGINT,
    idempotency_key VARCHAR(100) NOT NULL UNIQUE,
    created_at      TIMESTAMP    NOT NULL DEFAULT now(),
    -- 사용은 마이너스, 지급·반환은 플러스
    CONSTRAINT coin_ledger_amount_sign CHECK (
        (reason = 'REPORT_USE' AND amount < 0) OR (reason <> 'REPORT_USE' AND amount > 0))
);
CREATE INDEX coin_ledger_member_idx ON coin_ledger (member_id, id DESC);

-- ── REPORT: 생성 요청·상태·비교용 해시·결과 ──
CREATE TABLE report (
    id               BIGSERIAL PRIMARY KEY,
    member_id        BIGINT       NOT NULL REFERENCES member (id) ON DELETE CASCADE,
    request_key      VARCHAR(100) NOT NULL,
    type             VARCHAR(20)  NOT NULL CHECK (type IN ('BASIC')),
    status           VARCHAR(20)  NOT NULL CHECK (status IN ('REQUESTED', 'SUCCEEDED', 'FAILED')),
    coin_cost        INT          NOT NULL CHECK (coin_cost >= 0),
    rating_hash      CHAR(64)     NOT NULL,
    catalog_version  VARCHAR(20)  NOT NULL,
    input_snapshot   JSONB        NOT NULL,
    result           JSONB,
    error_code       VARCHAR(50),
    created_at       TIMESTAMP    NOT NULL DEFAULT now(),
    completed_at     TIMESTAMP,
    CONSTRAINT report_request_key_uk UNIQUE (member_id, request_key),
    CONSTRAINT report_succeeded_has_result CHECK (status <> 'SUCCEEDED' OR result IS NOT NULL)
);
-- 회원당 진행 중 레포트는 1건
CREATE UNIQUE INDEX report_one_in_progress_uk ON report (member_id) WHERE status = 'REQUESTED';
CREATE INDEX report_member_created_idx ON report (member_id, created_at DESC);

-- ── PUSH_SUBSCRIPTION: 퀘스트 알림 구독 (기기마다 1건) ──
CREATE TABLE push_subscription (
    id           BIGSERIAL PRIMARY KEY,
    member_id    BIGINT        NOT NULL REFERENCES member (id) ON DELETE CASCADE,
    endpoint     VARCHAR(1000) NOT NULL UNIQUE,
    p256dh       VARCHAR(200)  NOT NULL,
    auth         VARCHAR(200)  NOT NULL,
    created_at   TIMESTAMP     NOT NULL DEFAULT now(),
    last_sent_at TIMESTAMP
);
CREATE INDEX push_subscription_member_idx ON push_subscription (member_id);
