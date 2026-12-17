package com.chwichi.backend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** W02-4-1 12/2: DB 평가 → Python 요청 조립 → 샘플 응답 왕복 */
@SpringBootTest(properties = {
		"POSTGRES_HOST=unused", "POSTGRES_PORT=0", "POSTGRES_DB=unused",
		"POSTGRES_USER=unused", "POSTGRES_PASSWORD=unused",
		"DEV_REPORT_CHECK_ENABLED=true", "AI_CLIENT=sample" })
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("dev")
class ReportCheckIntegrationTest {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@BeforeEach
	void clearRatings() {
		jdbcTemplate.update("delete from rating");
	}

	@Test
	void 평가한_항목만_메모_없이_담아_보내고_샘플_응답을_받는다() throws Exception {
		// 테스트 회원(1): 평가 2개, 메모만 있고 평가 없는 항목 1개. 다른 회원(2)의 평가 1개
		jdbcTemplate.update("insert into rating (member_id, item_id, rating, memo) values (1, 1, 'HIGH', '비밀 메모')");
		jdbcTemplate.update("insert into rating (member_id, item_id, rating, memo) values (1, 2, null, '메모만 있음')");
		jdbcTemplate.update("insert into rating (member_id, item_id, rating) values (1, 4, 'LOW')");
		jdbcTemplate.update("insert into rating (member_id, item_id, rating) values (2, 3, 'MID')");

		mockMvc.perform(post("/api/dev/report-check"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.sentRequest.reportType").value("BASIC"))
				.andExpect(jsonPath("$.sentRequest.catalogVersion").value("sample-v1"))
				.andExpect(jsonPath("$.sentRequest.items.length()").value(2))
				.andExpect(jsonPath("$.sentRequest.items[0].itemId").value("ACT-001"))
				.andExpect(jsonPath("$.sentRequest.items[0].categoryId").value("C-ACT"))
				.andExpect(jsonPath("$.sentRequest.items[0].rating").value("HIGH"))
				.andExpect(jsonPath("$.sentRequest.items[1].itemId").value("FOOD-001"))
				.andExpect(jsonPath("$.sentRequest.items[1].categoryId").value("C-FOOD"))
				.andExpect(jsonPath("$.sentRequest.items[0].memo").doesNotExist())
				.andExpect(jsonPath("$.sentRequest.items[0].isCustom").doesNotExist())
				.andExpect(jsonPath("$.receivedResponse.requestId")
						.value(Matchers.startsWith("chk_")))
				.andExpect(jsonPath("$.receivedResponse.meta.isSample").value(true));
	}

	@Test
	void 응답의_requestId는_보낸_요청과_같다() throws Exception {
		jdbcTemplate.update("insert into rating (member_id, item_id, rating) values (1, 1, 'MID')");

		String body = mockMvc.perform(post("/api/dev/report-check"))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();

		String sent = com.jayway.jsonpath.JsonPath.read(body, "$.sentRequest.requestId");
		String received = com.jayway.jsonpath.JsonPath.read(body, "$.receivedResponse.requestId");
		org.assertj.core.api.Assertions.assertThat(received).isEqualTo(sent);
	}

	@Test
	void 평가가_없으면_Python을_부르지_않고_400() throws Exception {
		jdbcTemplate.update("insert into rating (member_id, item_id, rating, memo) values (1, 2, null, '메모만 있음')");

		mockMvc.perform(post("/api/dev/report-check"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("REPORT_NO_RATINGS"));
	}
}
