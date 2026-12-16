-- W02-4-1 연결 검증용 샘플 데이터. 실제 기본 항목은 W03-1-2에서 확정
-- 재실행해도 중복되지 않도록 고정 id + ON CONFLICT 사용
INSERT INTO member (id, name, terms_agreed_at) VALUES
    (1, '테스트 회원', now()),
    (2, '다른 회원', now())
ON CONFLICT (id) DO NOTHING;

INSERT INTO category (id, code, name, sort_order, catalog_version) VALUES
    (1, 'C-ACT', '창작·감상 활동', 1, 'sample-v1'),
    (2, 'C-FOOD', '음식', 2, 'sample-v1')
ON CONFLICT (id) DO NOTHING;

INSERT INTO item (id, category_id, code, name, catalog_version) VALUES
    (1, 1, 'ACT-001', '소설 읽기', 'sample-v1'),
    (2, 1, 'ACT-002', '그림 그리기', 'sample-v1'),
    (3, 1, 'ACT-003', '방탈출', 'sample-v1'),
    (4, 2, 'FOOD-001', '마라탕 먹기', 'sample-v1'),
    (5, 2, 'FOOD-002', '직접 빵 굽기', 'sample-v1')
ON CONFLICT (id) DO NOTHING;

-- 고정 id로 넣었으므로 이후 자동 증가 값이 겹치지 않게 맞춤
SELECT setval('member_id_seq', GREATEST((SELECT MAX(id) FROM member), 1));
SELECT setval('category_id_seq', GREATEST((SELECT MAX(id) FROM category), 1));
SELECT setval('item_id_seq', GREATEST((SELECT MAX(id) FROM item), 1));
