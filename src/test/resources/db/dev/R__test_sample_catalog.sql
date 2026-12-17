-- 테스트 전용 샘플 카탈로그 (테스트 클래스패스에만 있어서 로컬 실행·운영에는 들어가지 않음)
-- dev 프로파일로 뜨는 테스트가 고정 id·코드(ACT-001 등)로 검증할 수 있게 함
-- 반복 실행(R__)이므로 내용이 바뀔 때만 다시 실행되고, 고정 id + ON CONFLICT DO NOTHING으로 중복을 막음
INSERT INTO category (id, code, name, group_code, sort_order, catalog_version) VALUES
    (1, 'C-ACT', '창작·감상 활동', 'ACT', 1, 'sample-v1'),
    (2, 'C-FOOD', '음식', 'FOD', 2, 'sample-v1')
ON CONFLICT DO NOTHING;

INSERT INTO item (id, category_id, code, name, catalog_version) VALUES
    (1, 1, 'ACT-001', '소설 읽기', 'sample-v1'),
    (2, 1, 'ACT-002', '그림 그리기', 'sample-v1'),
    (3, 1, 'ACT-003', '방탈출', 'sample-v1'),
    (4, 2, 'FOOD-001', '마라탕 먹기', 'sample-v1'),
    (5, 2, 'FOOD-002', '직접 빵 굽기', 'sample-v1')
ON CONFLICT DO NOTHING;

-- 고정 id로 넣었으므로 이후 자동 증가 값이 겹치지 않게 맞춤 (시퀀스를 뒤로 되돌리지 않도록 현재 값과 비교)
SELECT setval('category_id_seq', GREATEST((SELECT MAX(id) FROM category), (SELECT last_value FROM category_id_seq), 1));
SELECT setval('item_id_seq', GREATEST((SELECT MAX(id) FROM item), (SELECT last_value FROM item_id_seq), 1));
