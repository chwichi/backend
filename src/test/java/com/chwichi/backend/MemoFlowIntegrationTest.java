package com.chwichi.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** W03-4-1: 인라인 메모 저장·조회와 평가와의 독립성, 글자 수 제한 */
@SpringBootTest(properties = {
		"POSTGRES_HOST=unused", "POSTGRES_PORT=0", "POSTGRES_DB=unused",
		"POSTGRES_USER=unused", "POSTGRES_PASSWORD=unused" })
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("dev")
class MemoFlowIntegrationTest {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@BeforeEach
	void clearRatings() {
		jdbcTemplate.update("delete from rating");
	}

	@Test
	void 메모를_저장하면_항목_조회에_함께_나온다() throws Exception {
		putMemo("ACT-001", "{\"memo\":\"재밌었어요\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.itemId").value("ACT-001"))
				.andExpect(jsonPath("$.memo").value("재밌었어요"));

		mockMvc.perform(get("/api/categories/1/items"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].memo").value("재밌었어요"))
				.andExpect(jsonPath("$[0].rating").doesNotExist())
				.andExpect(jsonPath("$[1].memo").doesNotExist());
	}

	@Test
	void 메모만_있는_항목은_평가_완료로_세지_않는다() throws Exception {
		putMemo("ACT-001", "{\"memo\":\"메모만\"}").andExpect(status().isOk());

		mockMvc.perform(get("/api/categories"))
				.andExpect(jsonPath("$[0].ratedCount").value(0));
		assertThat(jdbcTemplate.queryForObject(
				"select count(*) from rating where rating is null and memo is not null", Integer.class))
				.isEqualTo(1);
		assertThat(jdbcTemplate.queryForObject("select rated_at from rating", Timestamp.class)).isNull();
	}

	@Test
	void 평가를_바꾸거나_해제해도_메모가_남는다() throws Exception {
		putMemo("ACT-001", "{\"memo\":\"기억할 것\"}").andExpect(status().isOk());

		putRating("ACT-001", "{\"rating\":\"HIGH\"}").andExpect(status().isOk());
		mockMvc.perform(get("/api/categories/1/items"))
				.andExpect(jsonPath("$[0].rating").value("HIGH"))
				.andExpect(jsonPath("$[0].memo").value("기억할 것"));

		putRating("ACT-001", "{\"rating\":null}").andExpect(status().isOk());
		mockMvc.perform(get("/api/categories/1/items"))
				.andExpect(jsonPath("$[0].rating").doesNotExist())
				.andExpect(jsonPath("$[0].memo").value("기억할 것"));
	}

	@Test
	void 메모를_바꿔도_평가와_평가_시각은_그대로다() throws Exception {
		putRating("ACT-001", "{\"rating\":\"MID\"}").andExpect(status().isOk());
		Timestamp ratedAt = jdbcTemplate.queryForObject("select rated_at from rating", Timestamp.class);
		assertThat(ratedAt).isNotNull();

		putMemo("ACT-001", "{\"memo\":\"처음 메모\"}").andExpect(status().isOk());
		putMemo("ACT-001", "{\"memo\":\"바꾼 메모\"}").andExpect(status().isOk());

		mockMvc.perform(get("/api/categories/1/items"))
				.andExpect(jsonPath("$[0].rating").value("MID"))
				.andExpect(jsonPath("$[0].memo").value("바꾼 메모"));
		assertThat(jdbcTemplate.queryForObject("select rated_at from rating", Timestamp.class))
				.isEqualTo(ratedAt);
		assertThat(jdbcTemplate.queryForObject("select count(*) from rating", Integer.class)).isEqualTo(1);
		mockMvc.perform(get("/api/categories"))
				.andExpect(jsonPath("$[0].ratedCount").value(1));
	}

	@Test
	void 메모를_비우면_삭제되고_평가는_남는다() throws Exception {
		putRating("ACT-001", "{\"rating\":\"LOW\"}").andExpect(status().isOk());
		putMemo("ACT-001", "{\"memo\":\"지울 메모\"}").andExpect(status().isOk());

		putMemo("ACT-001", "{\"memo\":\"   \"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.memo").doesNotExist());

		mockMvc.perform(get("/api/categories/1/items"))
				.andExpect(jsonPath("$[0].rating").value("LOW"))
				.andExpect(jsonPath("$[0].memo").doesNotExist());
	}

	@Test
	void 메모를_null로_보내도_삭제되고_행이_없으면_새로_만들지_않는다() throws Exception {
		putMemo("ACT-001", "{\"memo\":null}").andExpect(status().isOk());
		assertThat(jdbcTemplate.queryForObject("select count(*) from rating", Integer.class)).isZero();

		putMemo("ACT-002", "{\"memo\":\"있다가\"}").andExpect(status().isOk());
		putMemo("ACT-002", "{\"memo\":null}").andExpect(status().isOk());
		mockMvc.perform(get("/api/categories/1/items"))
				.andExpect(jsonPath("$[1].memo").doesNotExist());
	}

	@Test
	void 앞뒤_공백은_지우고_저장된_값을_돌려준다() throws Exception {
		putMemo("ACT-001", "{\"memo\":\"  좋아요  \"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.memo").value("좋아요"));
	}

	@Test
	void 스무_글자까지_저장되고_스물한_글자는_400이다() throws Exception {
		String twenty = "가".repeat(20);
		putMemo("ACT-001", "{\"memo\":\"" + twenty + "\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.memo").value(twenty));

		putMemo("ACT-001", "{\"memo\":\"" + twenty + "나\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("MEMO_TOO_LONG"));

		mockMvc.perform(get("/api/categories/1/items"))
				.andExpect(jsonPath("$[0].memo").value(twenty));
	}

	@Test
	void 이모지는_한_글자로_센다() throws Exception {
		// 😀 는 UTF-16으로 2칸이지만 1글자. 20개는 통과, 21개는 거부
		String twentyEmoji = "😀".repeat(20);
		putMemo("ACT-001", "{\"memo\":\"" + twentyEmoji + "\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.memo").value(twentyEmoji));

		putMemo("ACT-002", "{\"memo\":\"" + twentyEmoji + "😀\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("MEMO_TOO_LONG"));
	}

	@Test
	void 줄바꿈이_있으면_400이다() throws Exception {
		putMemo("ACT-001", "{\"memo\":\"첫줄\\n둘째줄\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

	@Test
	void 깨진_본문은_400이고_DB가_바뀌지_않는다() throws Exception {
		putMemo("ACT-001", "{\"memo\":\"유지\"}").andExpect(status().isOk());

		putMemo("ACT-001", "{\"memo\":")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));

		mockMvc.perform(get("/api/categories/1/items"))
				.andExpect(jsonPath("$[0].memo").value("유지"));
	}

	@Test
	void 없는_항목은_404() throws Exception {
		putMemo("NOPE-999", "{\"memo\":\"x\"}")
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("ITEM_NOT_FOUND"));
	}

	@Test
	void 다른_회원의_메모는_보이지_않고_덮어쓰지도_않는다() throws Exception {
		jdbcTemplate.update("insert into rating (member_id, item_id, memo) values (2, 1, '다른 회원 메모')");

		mockMvc.perform(get("/api/categories/1/items"))
				.andExpect(jsonPath("$[0].memo").doesNotExist());

		putMemo("ACT-001", "{\"memo\":\"내 메모\"}").andExpect(status().isOk());
		assertThat(jdbcTemplate.queryForObject(
				"select memo from rating where member_id = 2 and item_id = 1", String.class))
				.isEqualTo("다른 회원 메모");
	}

	@Test
	void memo_키가_없는_본문은_400이고_기존_메모를_지우지_않는다() throws Exception {
		putMemo("ACT-001", "{\"memo\":\"유지\"}").andExpect(status().isOk());

		putMemo("ACT-001", "{}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
		putMemo("ACT-001", "{\"memoo\":\"오타\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));

		mockMvc.perform(get("/api/categories/1/items"))
				.andExpect(jsonPath("$[0].memo").value("유지"));
	}

	@Test
	void rating_키가_없는_본문은_400이고_기존_평가를_지우지_않는다() throws Exception {
		putRating("ACT-001", "{\"rating\":\"HIGH\"}").andExpect(status().isOk());

		putRating("ACT-001", "{}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));

		mockMvc.perform(get("/api/categories/1/items"))
				.andExpect(jsonPath("$[0].rating").value("HIGH"));
		// 해제는 null을 직접 보낼 때만
		putRating("ACT-001", "{\"rating\":null}").andExpect(status().isOk());
		mockMvc.perform(get("/api/categories/1/items"))
				.andExpect(jsonPath("$[0].rating").doesNotExist());
	}

	@Test
	void 탭_줄구분문자_NUL_짝없는_서로게이트는_400이다() throws Exception {
		// JSON 이스케이프로 보냄: 탭, U+2028, U+2029, U+0085, NUL, 짝 없는 서로게이트
		for (String bad : new String[] { "a\\tb", "a\\u2028b", "a\\u2029b", "a\\u0085b", "a\\u0000b", "a\\ud800b" }) {
			putMemo("ACT-001", "{\"memo\":\"" + bad + "\"}")
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
		}
		assertThat(jdbcTemplate.queryForObject("select count(*) from rating", Integer.class)).isZero();
	}

	@Test
	void 형식과_길이는_항목을_찾기_전에_검사한다() throws Exception {
		putMemo("NOPE-999", "{\"memo\":\"" + "가".repeat(21) + "\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("MEMO_TOO_LONG"));
		putMemo("NOPE-999", "{\"memo\":\"a\\u0000b\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

	@Test
	void 아주_긴_메모도_400이다() throws Exception {
		putMemo("ACT-001", "{\"memo\":\"" + "가".repeat(200_000) + "\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("MEMO_TOO_LONG"));
	}

	@Test
	void 메모를_지워도_다른_회원의_메모는_그대로다() throws Exception {
		jdbcTemplate.update("insert into rating (member_id, item_id, memo) values (2, 1, '다른 회원 메모')");
		putMemo("ACT-001", "{\"memo\":\"내 메모\"}").andExpect(status().isOk());

		putMemo("ACT-001", "{\"memo\":null}").andExpect(status().isOk());

		assertThat(jdbcTemplate.queryForObject(
				"select memo from rating where member_id = 2 and item_id = 1", String.class))
				.isEqualTo("다른 회원 메모");
	}

	private ResultActions putMemo(String itemId, String body) throws Exception {
		return mockMvc.perform(put("/api/ratings/{itemId}/memo", itemId)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body));
	}

	private ResultActions putRating(String itemId, String body) throws Exception {
		return mockMvc.perform(put("/api/ratings/{itemId}", itemId)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body));
	}
}
