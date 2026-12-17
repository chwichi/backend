-- 개발 전용 데이터 (dev 프로파일에서만 db/dev 위치를 읽음. 운영에는 적용되지 않음)
-- 카테고리·항목은 정식 마이그레이션(V4 임시 카탈로그)으로 들어가므로 여기에는 넣지 않음. 테스트용 샘플 카탈로그는 src/test/resources/db/dev
-- 반복 실행(R__)이므로 내용이 바뀔 때만 다시 실행되고, 고정 id + ON CONFLICT DO NOTHING으로 중복을 막음
INSERT INTO member (id, name, terms_agreed_at) VALUES
    (1, '테스트 회원', now()),
    (2, '다른 회원', now())
ON CONFLICT DO NOTHING;

-- 고정 id로 넣었으므로 이후 자동 증가 값이 겹치지 않게 맞춤 (시퀀스를 뒤로 되돌리지 않도록 현재 값과 비교)
SELECT setval('member_id_seq', GREATEST((SELECT MAX(id) FROM member), (SELECT last_value FROM member_id_seq), 1));
