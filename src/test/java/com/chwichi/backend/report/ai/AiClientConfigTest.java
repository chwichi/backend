package com.chwichi.backend.report.ai;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import com.chwichi.backend.TestcontainersConfiguration;

/** chwichi.ai.client 값에 따라 실제 앱 설정으로 올바른 구현이 등록되는지 확인 */
class AiClientConfigTest {

	@Nested
	@SpringBootTest(properties = {
			"POSTGRES_HOST=unused", "POSTGRES_PORT=0", "POSTGRES_DB=unused",
			"POSTGRES_USER=unused", "POSTGRES_PASSWORD=unused",
			"AI_CLIENT=http", "AI_BASE_URL=http://127.0.0.1:1", "AI_INTERNAL_TOKEN=config-test-token" })
	@Import(TestcontainersConfiguration.class)
	class HttpMode {

		@Autowired
		AiReportClient client;

		@Test
		void HTTP_구현이_등록된다() {
			assertThat(client).isInstanceOf(HttpAiReportClient.class);
		}
	}

	@Nested
	@SpringBootTest(properties = {
			"POSTGRES_HOST=unused", "POSTGRES_PORT=0", "POSTGRES_DB=unused",
			"POSTGRES_USER=unused", "POSTGRES_PASSWORD=unused" })
	@Import(TestcontainersConfiguration.class)
	class DefaultMode {

		@Autowired
		AiReportClient client;

		@Test
		void 기본값은_샘플_구현이다() {
			assertThat(client).isInstanceOf(SampleAiReportClient.class);
		}
	}
}
