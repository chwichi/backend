package com.chwichi.backend.report.ai;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import com.chwichi.backend.TestcontainersConfiguration;

/** chwichi.ai.client 값에 따라 실제 앱 설정으로 올바른 구현이 등록되는지 확인 */
class AiClientConfigTest {

	@Nested
	@SpringBootTest(properties = {
			"POSTGRES_HOST=unused", "POSTGRES_PORT=0", "POSTGRES_DB=unused",
			"POSTGRES_USER=unused", "POSTGRES_PASSWORD=unused",
			"AI_CLIENT=http", "AI_BASE_URL=http://127.0.0.1:1", "AI_INTERNAL_TOKEN=config-test-token" })
	@Import(TestcontainersConfiguration.class)
	@ActiveProfiles("dev")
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
	@ActiveProfiles("dev")
	class DefaultMode {

		@Autowired
		AiReportClient client;

		@Test
		void 기본값은_샘플_구현이다() {
			assertThat(client).isInstanceOf(SampleAiReportClient.class);
		}
	}

	/** 설정이 없을 때 샘플 구현이 조용히 등록되면 운영에서 가짜 레포트가 나갈 수 있음 */
	@Test
	void chwichi_ai_client_값이_없으면_어떤_구현도_등록하지_않는다() {
		new ApplicationContextRunner().withUserConfiguration(AiClientConfig.class)
				.run(context -> assertThat(context.getBeansOfType(AiReportClient.class)).isEmpty());
	}
}
