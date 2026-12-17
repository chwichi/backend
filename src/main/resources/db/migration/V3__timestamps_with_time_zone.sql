-- 시간 컬럼을 시간대 있는 형식(timestamptz)으로 바꿈 (배포 전, W03-6-1 준비)
-- 시간대 없는 TIMESTAMP는 DB 연결 시간대에 따라 값이 달라져(로컬 한국 시간 / 서버 UTC) 일일 퀘스트의 날짜 경계가 어긋날 수 있음
-- 기존 값은 한국 시간으로 기록된 개발용 데이터이므로 Asia/Seoul 기준으로 해석함 (운영 DB에는 아직 데이터 없음)
ALTER TABLE member
    ALTER COLUMN email_verified_at TYPE TIMESTAMPTZ USING email_verified_at AT TIME ZONE 'Asia/Seoul',
    ALTER COLUMN terms_agreed_at   TYPE TIMESTAMPTZ USING terms_agreed_at   AT TIME ZONE 'Asia/Seoul',
    ALTER COLUMN ai_consented_at   TYPE TIMESTAMPTZ USING ai_consented_at   AT TIME ZONE 'Asia/Seoul',
    ALTER COLUMN created_at        TYPE TIMESTAMPTZ USING created_at        AT TIME ZONE 'Asia/Seoul';

ALTER TABLE rating
    ALTER COLUMN rated_at   TYPE TIMESTAMPTZ USING rated_at   AT TIME ZONE 'Asia/Seoul',
    ALTER COLUMN updated_at TYPE TIMESTAMPTZ USING updated_at AT TIME ZONE 'Asia/Seoul';

ALTER TABLE daily_quest
    ALTER COLUMN completed_at TYPE TIMESTAMPTZ USING completed_at AT TIME ZONE 'Asia/Seoul',
    ALTER COLUMN deleted_at   TYPE TIMESTAMPTZ USING deleted_at   AT TIME ZONE 'Asia/Seoul',
    ALTER COLUMN created_at   TYPE TIMESTAMPTZ USING created_at   AT TIME ZONE 'Asia/Seoul';

ALTER TABLE coin_ledger
    ALTER COLUMN created_at TYPE TIMESTAMPTZ USING created_at AT TIME ZONE 'Asia/Seoul';

ALTER TABLE report
    ALTER COLUMN created_at   TYPE TIMESTAMPTZ USING created_at   AT TIME ZONE 'Asia/Seoul',
    ALTER COLUMN completed_at TYPE TIMESTAMPTZ USING completed_at AT TIME ZONE 'Asia/Seoul';

ALTER TABLE push_subscription
    ALTER COLUMN created_at   TYPE TIMESTAMPTZ USING created_at   AT TIME ZONE 'Asia/Seoul',
    ALTER COLUMN last_sent_at TYPE TIMESTAMPTZ USING last_sent_at AT TIME ZONE 'Asia/Seoul';
