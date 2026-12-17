package com.chwichi.backend.report.ai;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

import tools.jackson.databind.json.JsonMapper;

/** chwichi.ai.client 값으로 샘플·HTTP 구현 중 하나를 등록함. 값이 없으면 어느 쪽도 등록하지 않음(운영에서 샘플 응답이 조용히 나가지 않게) */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AiProperties.class)
public class AiClientConfig {

	@Bean
	@ConditionalOnProperty(name = "chwichi.ai.client", havingValue = "sample")
	AiReportClient sampleAiReportClient(JsonMapper jsonMapper) {
		return new SampleAiReportClient(jsonMapper);
	}

	@Bean
	@ConditionalOnProperty(name = "chwichi.ai.client", havingValue = "http")
	AiReportClient httpAiReportClient(RestClient.Builder restClientBuilder, AiProperties properties) {
		return HttpAiReportClient.create(restClientBuilder, properties);
	}
}
