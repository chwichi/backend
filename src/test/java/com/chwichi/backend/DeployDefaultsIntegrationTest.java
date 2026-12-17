package com.chwichi.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 배포 전 정리: dev 프로파일 없이(운영과 같은 기본 설정으로) 시작했을 때의 모습.
 * 샘플 데이터·고정 회원·개발용 API가 새어 나오지 않고, 오류 응답이 한 가지 형식으로 나가는지 확인함
 */
class DeployDefaultsIntegrationTest {

	@Nested
	@SpringBootTest(properties = { "POSTGRES_HOST=unused", "POSTGRES_PORT=0", "POSTGRES_DB=unused",
			"POSTGRES_USER=unused", "POSTGRES_PASSWORD=unused", "AI_BASE_URL=http://127.0.0.1:1",
			"AI_INTERNAL_TOKEN=deploy-test-token", "DEV_REPORT_CHECK_ENABLED=true",
			// 로컬 .env에 spring.profiles.active=dev가 있어도 dev가 켜지지 않게 비움
			"spring.profiles.active=" })
	@AutoConfigureMockMvc
	@Import(TestcontainersConfiguration.class)
	class WithoutDevProfile {

		@Autowired
		MockMvc mockMvc;

		@Autowired
		JdbcTemplate jdbc;

		@Test
		void 샘플_회원과_샘플_항목은_들어가지_않고_임시_카탈로그만_있다() {
			assertThat(jdbc.queryForObject("select count(*) from member", Integer.class)).isZero();
			assertThat(jdbc.queryForObject("select count(*) from category where catalog_version <> 'draft-v1'",
					Integer.class)).isZero();
			assertThat(jdbc.queryForObject("select count(*) from item where catalog_version <> 'draft-v1'",
					Integer.class)).isZero();
			assertThat(jdbc.queryForObject("select count(*) from category", Integer.class)).isEqualTo(40);
			assertThat(jdbc.queryForObject("select count(*) from item", Integer.class)).isEqualTo(400);
			// 상위 묶음은 활동 12·장소 13·음식 15개 분야
			assertThat(jdbc.queryForList("select group_code || ':' || count(*) from category group by group_code order by group_code",
					String.class)).containsExactly("ACT:12", "FOD:15", "PLC:13");
			// 분야마다 10개씩, 비어 있는 카테고리는 없음
			assertThat(jdbc.queryForObject(
					"select count(*) from category c where (select count(*) from item i where i.category_id = c.id) <> 10",
					Integer.class)).isZero();
		}

		@Test
		void 회원을_알_수_없으면_401이고_고정_회원으로_동작하지_않는다() throws Exception {
			mockMvc.perform(get("/api/categories"))
					.andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
			mockMvc.perform(put("/api/ratings/ACT-001").contentType(MediaType.APPLICATION_JSON)
					.content("{\"rating\":\"HIGH\"}"))
					.andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
			assertThat(jdbc.queryForObject("select count(*) from rating", Integer.class)).isZero();
		}

		@Test
		void 개발용_점검_API는_환경_변수로_켜도_등록되지_않는다() throws Exception {
			mockMvc.perform(post("/api/dev/report-check"))
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.code").value("NOT_FOUND"));
		}

		@Test
		void 없는_경로는_공통_오류_형식의_404다() throws Exception {
			mockMvc.perform(get("/api/nope"))
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.code").value("NOT_FOUND"))
					.andExpect(jsonPath("$.message").isString());
		}

		@Test
		void 허용되지_않는_메서드는_공통_오류_형식의_405다() throws Exception {
			mockMvc.perform(post("/api/categories"))
					.andExpect(status().isMethodNotAllowed())
					.andExpect(header().string("Allow", "GET"))
					.andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
		}

		@Test
		void 지원하지_않는_본문_형식은_공통_오류_형식의_415다() throws Exception {
			mockMvc.perform(put("/api/ratings/ACT-001").contentType(MediaType.TEXT_PLAIN).content("HIGH"))
					.andExpect(status().isUnsupportedMediaType())
					.andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
		}

		@Test
		void 시간_컬럼은_모두_시간대가_있는_형식이다() {
			assertThat(jdbc.queryForObject("""
					select count(*) from information_schema.columns
					where table_schema = 'public' and data_type = 'timestamp without time zone'
					  and table_name <> 'flyway_schema_history'
					""", Integer.class)).isZero();
		}
	}

	@Nested
	@SpringBootTest(properties = { "POSTGRES_HOST=unused", "POSTGRES_PORT=0", "POSTGRES_DB=unused",
			"POSTGRES_USER=unused", "POSTGRES_PASSWORD=unused", "AI_BASE_URL=http://127.0.0.1:1",
			"AI_INTERNAL_TOKEN=deploy-test-token", "DEV_MEMBER_ID=77" })
	@AutoConfigureMockMvc
	@Import(TestcontainersConfiguration.class)
	class WithExplicitMemberId {

		@Autowired
		MockMvc mockMvc;

		@Autowired
		JdbcTemplate jdbc;

		@Test
		void DEV_MEMBER_ID를_명시하면_그_회원으로_동작한다() throws Exception {
			jdbc.update("insert into member (id, name, terms_agreed_at) values (77, '시험 회원', now()) on conflict do nothing");
			mockMvc.perform(get("/api/categories")).andExpect(status().isOk());
		}
	}
}
