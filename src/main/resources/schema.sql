-- W02-4-1 연결 검증용 최소 스키마 (W02-1-1 ERD의 MEMBER·CATEGORY·ITEM·RATING 일부 컬럼)
CREATE TABLE IF NOT EXISTS member (
    id         BIGSERIAL PRIMARY KEY,
    name       VARCHAR(100) NOT NULL,
    created_at TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS category (
    id              BIGSERIAL PRIMARY KEY,
    code            VARCHAR(30)  NOT NULL UNIQUE,
    name            VARCHAR(100) NOT NULL,
    sort_order      INT          NOT NULL,
    catalog_version VARCHAR(20)  NOT NULL
);

CREATE TABLE IF NOT EXISTS item (
    id              BIGSERIAL PRIMARY KEY,
    category_id     BIGINT       NOT NULL REFERENCES category (id),
    code            VARCHAR(30)  NOT NULL UNIQUE,
    name            VARCHAR(200) NOT NULL,
    catalog_version VARCHAR(20)  NOT NULL,
    active          BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS rating (
    member_id  BIGINT       NOT NULL REFERENCES member (id),
    item_id    BIGINT       NOT NULL REFERENCES item (id),
    rating     VARCHAR(10)  CHECK (rating IN ('HIGH', 'MID', 'LOW')),
    memo       VARCHAR(1000),
    updated_at TIMESTAMP    NOT NULL DEFAULT now(),
    PRIMARY KEY (member_id, item_id)
);
