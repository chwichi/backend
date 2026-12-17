package com.chwichi.backend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.assertj.core.api.Assertions.assertThat;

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

/** W02-4-1 12/1 몫: Spring → DB 샘플 저장·조회와 실패 사례 */
@SpringBootTest(properties = {
		"POSTGRES_HOST=unused", "POSTGRES_PORT=0", "POSTGRES_DB=unused",
		"POSTGRES_USER=unused", "POSTGRES_PASSWORD=unused" })
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("dev")
class RatingFlowIntegrationTest {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@BeforeEach
	void clearRatings() {
		jdbcTemplate.update("delete from rating");
	}

	@Test
	void 카테고리_목록과_항목_수를_조회한다() throws Exception {
		mockMvc.perform(get("/api/categories"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)))
				.andExpect(jsonPath("$[0].code").value("C-ACT"))
				.andExpect(jsonPath("$[0].group").value("ACT"))
				.andExpect(jsonPath("$[0].name").value("창작·감상 활동"))
				.andExpect(jsonPath("$[0].totalCount").value(3))
				.andExpect(jsonPath("$[0].ratedCount").value(0));
	}

	@Test
	void 평가를_저장하면_다시_조회된다() throws Exception {
		putRating("ACT-001", "{\"rating\":\"HIGH\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.rating").value("HIGH"));

		mockMvc.perform(get("/api/categories/1/items"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].itemId").value("ACT-001"))
				.andExpect(jsonPath("$[0].rating").value("HIGH"))
				.andExpect(jsonPath("$[1].rating").doesNotExist());

		mockMvc.perform(get("/api/categories"))
				.andExpect(jsonPath("$[0].ratedCount").value(1));
	}

	@Test
	void 평가를_바꾸면_같은_행이_갱신된다() throws Exception {
		putRating("ACT-001", "{\"rating\":\"HIGH\"}").andExpect(status().isOk());
		putRating("ACT-001", "{\"rating\":\"LOW\"}").andExpect(status().isOk());

		assertThat(jdbcTemplate.queryForObject("select count(*) from rating", Integer.class)).isEqualTo(1);
		mockMvc.perform(get("/api/categories/1/items"))
				.andExpect(jsonPath("$[0].rating").value("LOW"));
	}

	@Test
	void 평가를_해제하면_미평가로_조회된다() throws Exception {
		putRating("ACT-001", "{\"rating\":\"HIGH\"}").andExpect(status().isOk());
		putRating("ACT-001", "{\"rating\":null}").andExpect(status().isOk());

		mockMvc.perform(get("/api/categories/1/items"))
				.andExpect(jsonPath("$[0].rating").doesNotExist());
		mockMvc.perform(get("/api/categories"))
				.andExpect(jsonPath("$[0].ratedCount").value(0));
	}

	@Test
	void 잘못된_평가_값은_400이고_DB가_바뀌지_않는다() throws Exception {
		putRating("ACT-001", "{\"rating\":\"HIGH\"}").andExpect(status().isOk());

		putRating("ACT-001", "{\"rating\":\"GREAT\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));

		mockMvc.perform(get("/api/categories/1/items"))
				.andExpect(jsonPath("$[0].rating").value("HIGH"));
	}

	@Test
	void 없는_항목은_404() throws Exception {
		putRating("NOPE-999", "{\"rating\":\"HIGH\"}")
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("ITEM_NOT_FOUND"));
	}

	@Test
	void 없는_카테고리는_404() throws Exception {
		mockMvc.perform(get("/api/categories/999/items"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("CATEGORY_NOT_FOUND"));
	}

	@Test
	void 다른_회원의_평가는_보이지_않는다() throws Exception {
		jdbcTemplate.update("insert into rating (member_id, item_id, rating) values (2, 1, 'LOW')");

		mockMvc.perform(get("/api/categories/1/items"))
				.andExpect(jsonPath("$[0].rating").doesNotExist());
		mockMvc.perform(get("/api/categories"))
				.andExpect(jsonPath("$[0].ratedCount").value(0));
	}

	private org.springframework.test.web.servlet.ResultActions putRating(String itemId, String body)
			throws Exception {
		return mockMvc.perform(put("/api/ratings/{itemId}", itemId)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body));
	}
}
