package com.chwichi.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import com.chwichi.backend.rating.RatingService;
import com.chwichi.backend.rating.RatingValue;

/** W03-2-1: Flyway로 만든 DB 구조의 제약(중복 키·잘못된 참조·잔액·진행 중 1건)과 평가 시각 기록 확인 */
@SpringBootTest(properties = {
		"POSTGRES_HOST=unused", "POSTGRES_PORT=0", "POSTGRES_DB=unused",
		"POSTGRES_USER=unused", "POSTGRES_PASSWORD=unused" })
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("dev")
class SchemaConstraintsIntegrationTest {

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	RatingService ratingService;

	/** 샘플 회원(1, 2)은 다른 테스트가 쓰므로 남기고, 이 테스트가 만든 회원만 지움(하위 데이터는 함께 삭제됨) */
	@AfterEach
	void deleteTestMembers() {
		jdbc.update("delete from member where id > 2");
	}

	private long newMember(String name) {
		return jdbc.queryForObject(
				"insert into member (name, terms_agreed_at) values (?, now()) returning id", Long.class, name);
	}

	private long newEmailMember(String email) {
		return jdbc.queryForObject("""
				insert into member (name, email, password_hash, terms_agreed_at)
				values ('이메일 회원', ?, 'hash', now()) returning id""", Long.class, email);
	}

	private void insertReport(long memberId, String key, String status, String resultJson) {
		jdbc.update("""
				insert into report (member_id, request_key, type, status, coin_cost, rating_hash,
				                    catalog_version, input_snapshot, result)
				values (?, ?, 'BASIC', ?, 30, repeat('a', 64), 'sample-v1', '{}'::jsonb, ?::jsonb)""",
				memberId, key, status, resultJson);
	}

	private void insertLedger(long memberId, int amount, String reason, String key) {
		jdbc.update("insert into coin_ledger (member_id, amount, reason, idempotency_key) values (?, ?, ?, ?)",
				memberId, amount, reason, key);
	}

	private void insertQuest(long memberId, String date, long categoryId, long itemId) {
		jdbc.update("insert into daily_quest (member_id, quest_date, category_id, item_id) values (?, ?::date, ?, ?)",
				memberId, date, categoryId, itemId);
	}

	// ── 회원 ──

	@Test
	void 새_회원은_평가가_하나도_없고_코인은_0으로_시작한다() {
		long id = newMember("새 회원");

		assertThat(jdbc.queryForObject("select count(*) from rating where member_id = ?", Integer.class, id)).isZero();
		assertThat(jdbc.queryForObject("select coin_balance from member where id = ?", Integer.class, id)).isZero();
	}

	@Test
	void 대소문자만_다른_이메일은_중복으로_막는다() {
		newEmailMember("Hello@Example.com");

		assertThatThrownBy(() -> newEmailMember("hello@example.com"))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void 이메일이_없는_소셜_회원은_여러_명이어도_된다() {
		assertThatCode(() -> {
			newMember("소셜 회원 1");
			newMember("소셜 회원 2");
		}).doesNotThrowAnyException();
	}

	@Test
	void 이메일만_있고_비밀번호가_없는_회원은_막는다() {
		assertThatThrownBy(() -> jdbc.update(
				"insert into member (name, email, terms_agreed_at) values ('x', 'a@b.com', now())"))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void 이름이_공백뿐이거나_동의_시각이_없는_회원은_막는다() {
		assertThatThrownBy(() -> newMember("   ")).isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> jdbc.update("insert into member (name) values ('동의 없음')"))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void 코인_잔액이_0_미만이_되는_것을_막는다() {
		long id = newMember("잔액 회원");

		assertThatThrownBy(() -> jdbc.update("update member set coin_balance = -1 where id = ?", id))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	// ── 소셜 계정 ──

	@Test
	void 같은_소셜_계정을_두_회원에_연결할_수_없다() {
		long a = newMember("A");
		long b = newMember("B");
		jdbc.update("insert into social_account (member_id, provider, provider_user_id) values (?, 'KAKAO', '1234')", a);

		assertThatThrownBy(() -> jdbc.update(
				"insert into social_account (member_id, provider, provider_user_id) values (?, 'KAKAO', '1234')", b))
				.isInstanceOf(DataIntegrityViolationException.class);
		// 제공자가 다르면 같은 번호여도 다른 계정
		assertThatCode(() -> jdbc.update(
				"insert into social_account (member_id, provider, provider_user_id) values (?, 'NAVER', '1234')", b))
				.doesNotThrowAnyException();
	}

	@Test
	void 알_수_없는_제공자와_없는_회원_참조를_막는다() {
		long a = newMember("A");

		assertThatThrownBy(() -> jdbc.update(
				"insert into social_account (member_id, provider, provider_user_id) values (?, 'APPLE', '1')", a))
				.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> jdbc.update(
				"insert into social_account (member_id, provider, provider_user_id) values (999999, 'KAKAO', '2')"))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	// ── 평가 ──

	@Test
	void 없는_회원이나_없는_항목의_평가는_막는다() {
		assertThatThrownBy(() -> jdbc.update("insert into rating (member_id, item_id, rating) values (999999, 1, 'HIGH')"))
				.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> jdbc.update("insert into rating (member_id, item_id, rating) values (1, 999999, 'HIGH')"))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void 평가_시각은_값이_바뀔_때만_갱신된다() {
		long member = 1L;
		jdbc.update("delete from rating where member_id = ?", member);

		// 해제 상태로 처음 저장하면 평가 시각이 없음
		ratingService.saveRating(member, "ACT-001", null);
		assertThat(ratedAt(member)).isNull();

		ratingService.saveRating(member, "ACT-001", RatingValue.HIGH);
		Object first = ratedAt(member);
		assertThat(first).isNotNull();

		// 같은 값 다시 저장: 그대로
		sleep();
		ratingService.saveRating(member, "ACT-001", RatingValue.HIGH);
		assertThat(ratedAt(member)).isEqualTo(first);

		// 다른 값으로 변경: 갱신
		sleep();
		ratingService.saveRating(member, "ACT-001", RatingValue.LOW);
		Object changed = ratedAt(member);
		assertThat(changed).isNotEqualTo(first);

		// 해제: 평가 시각은 그대로, 평가값은 null
		sleep();
		ratingService.saveRating(member, "ACT-001", null);
		assertThat(ratedAt(member)).isEqualTo(changed);
		assertThat(jdbc.queryForObject("select rating from rating where member_id = 1 and item_id = 1", String.class))
				.isNull();

		jdbc.update("delete from rating where member_id = ?", member);
	}

	private Object ratedAt(long memberId) {
		return jdbc.queryForObject("select rated_at from rating where member_id = ? and item_id = 1", Object.class,
				memberId);
	}

	private void sleep() {
		try {
			Thread.sleep(20);
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	// ── 코인 원장 ──

	@Test
	void 같은_키의_코인_기록은_두_번_넣을_수_없다() {
		long id = newMember("코인 회원");
		insertLedger(id, 20, "SIGNUP_BONUS", "signup:" + id);

		assertThatThrownBy(() -> insertLedger(id, 20, "SIGNUP_BONUS", "signup:" + id))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void 코인_기록의_금액과_사유가_맞지_않으면_막는다() {
		long id = newMember("코인 회원");

		assertThatThrownBy(() -> insertLedger(id, 0, "QUEST_REWARD", "k0"))
				.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> insertLedger(id, 30, "REPORT_USE", "k1"))
				.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> insertLedger(id, -1, "QUEST_REWARD", "k2"))
				.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> insertLedger(id, 1, "UNKNOWN", "k3"))
				.isInstanceOf(DataIntegrityViolationException.class);
		assertThatCode(() -> insertLedger(id, -30, "REPORT_USE", "use:1")).doesNotThrowAnyException();
	}

	// ── 레포트 ──

	@Test
	void 진행_중_레포트는_회원당_1건만_허용한다() {
		long id = newMember("레포트 회원");
		insertReport(id, "key-1", "REQUESTED", null);

		assertThatThrownBy(() -> insertReport(id, "key-2", "REQUESTED", null))
				.isInstanceOf(DataIntegrityViolationException.class);

		// 끝난 뒤에는 새로 요청할 수 있고, 다른 회원은 영향 없음
		jdbc.update("update report set status = 'FAILED' where member_id = ?", id);
		assertThatCode(() -> insertReport(id, "key-2", "REQUESTED", null)).doesNotThrowAnyException();
		long other = newMember("다른 회원");
		assertThatCode(() -> insertReport(other, "key-1", "REQUESTED", null)).doesNotThrowAnyException();
	}

	@Test
	void 같은_요청_키로_레포트를_두_번_만들_수_없다() {
		long id = newMember("레포트 회원");
		insertReport(id, "same-key", "FAILED", null);

		assertThatThrownBy(() -> insertReport(id, "same-key", "FAILED", null))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void 성공한_레포트는_결과가_있어야_한다() {
		long id = newMember("레포트 회원");

		assertThatThrownBy(() -> insertReport(id, "k", "SUCCEEDED", null))
				.isInstanceOf(DataIntegrityViolationException.class);
		assertThatCode(() -> insertReport(id, "k", "SUCCEEDED", "{\"ok\":true}")).doesNotThrowAnyException();
	}

	// ── 일일 퀘스트 ──

	@Test
	void 같은_날_같은_카테고리의_퀘스트는_1개만_허용한다() {
		long id = newMember("퀘스트 회원");
		insertQuest(id, "2026-12-12", 1, 1);

		assertThatThrownBy(() -> insertQuest(id, "2026-12-12", 1, 2))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void 소프트_삭제한_퀘스트가_있으면_같은_날_다시_받을_수_있다() {
		long id = newMember("퀘스트 회원");
		insertQuest(id, "2026-12-12", 1, 1);
		jdbc.update("update daily_quest set deleted_at = now() where member_id = ?", id);

		assertThatCode(() -> insertQuest(id, "2026-12-12", 1, 2)).doesNotThrowAnyException();
		// 다른 날, 다른 카테고리는 각각 가능
		assertThatCode(() -> {
			insertQuest(id, "2026-12-13", 1, 1);
			insertQuest(id, "2026-12-12", 2, 4);
		}).doesNotThrowAnyException();
	}

	@Test
	void 없는_항목이나_카테고리를_가리키는_퀘스트는_막는다() {
		long id = newMember("퀘스트 회원");

		assertThatThrownBy(() -> insertQuest(id, "2026-12-12", 1, 999999))
				.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> insertQuest(id, "2026-12-12", 999999, 1))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void 완료_상태와_완료_시각은_함께여야_한다() {
		long id = newMember("퀘스트 회원");

		assertThatThrownBy(() -> jdbc.update("""
				insert into daily_quest (member_id, quest_date, category_id, item_id, status)
				values (?, '2026-12-12', 1, 1, 'COMPLETED')""", id))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	// ── 푸시 구독 ──

	@Test
	void 같은_푸시_주소는_두_번_등록할_수_없다() {
		long id = newMember("푸시 회원");
		jdbc.update("insert into push_subscription (member_id, endpoint, p256dh, auth) values (?, 'https://p/1', 'k', 'a')", id);

		assertThatThrownBy(() -> jdbc.update(
				"insert into push_subscription (member_id, endpoint, p256dh, auth) values (?, 'https://p/1', 'k', 'a')", id))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	// ── 탈퇴 ──

	@Test
	void 회원을_지우면_회원의_모든_데이터가_함께_삭제된다() {
		long id = newMember("탈퇴 회원");
		jdbc.update("insert into social_account (member_id, provider, provider_user_id) values (?, 'GOOGLE', 'g-1')", id);
		jdbc.update("insert into rating (member_id, item_id, rating) values (?, 1, 'HIGH')", id);
		insertQuest(id, "2026-12-12", 1, 1);
		insertLedger(id, 20, "SIGNUP_BONUS", "signup:" + id);
		insertReport(id, "k", "FAILED", null);
		jdbc.update("insert into push_subscription (member_id, endpoint, p256dh, auth) values (?, 'https://p/del', 'k', 'a')", id);

		jdbc.update("delete from member where id = ?", id);

		for (String table : new String[] { "social_account", "rating", "daily_quest", "coin_ledger", "report",
				"push_subscription" }) {
			assertThat(jdbc.queryForObject("select count(*) from " + table + " where member_id = ?", Integer.class, id))
					.as(table).isZero();
		}
	}
}
