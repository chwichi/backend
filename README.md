# chwichi backend

## 로컬 실행

필요: Java 17, Docker

```bash
cp .env.example .env          # POSTGRES_PASSWORD 채우기 (.env는 커밋하지 않음)
docker compose up -d --wait   # PostgreSQL 16
./gradlew bootRun             # http://localhost:8080
```

- 시작할 때 `schema.sql`·`data.sql`이 실행되어 샘플 카테고리·항목이 들어감 (재실행해도 중복 없음)
- 로그인 연결 전이라 모든 요청은 테스트 회원(`chwichi.dev.member-id=1`)으로 처리됨

## 테스트

```bash
./gradlew test   # Docker 필요 (Testcontainers가 별도 PostgreSQL을 띄움)
```

## API (W02-4-1 연결 검증용)

| 메서드·경로 | 설명 | 오류 |
| --- | --- | --- |
| `GET /api/categories` | 카테고리 목록, 항목 수·평가 수 | 503 `DB_UNAVAILABLE` |
| `GET /api/categories/{id}/items` | 카테고리별 항목과 현재 평가 | 404 `CATEGORY_NOT_FOUND` |
| `PUT /api/ratings/{itemId}` | 평가 저장 `{"rating":"HIGH"\|"MID"\|"LOW"\|null}` | 400 `INVALID_INPUT`, 404 `ITEM_NOT_FOUND` |

`itemId`는 DB id가 아니라 기본 항목 코드(예: `ACT-001`)임
