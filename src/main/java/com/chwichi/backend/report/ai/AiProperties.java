package com.chwichi.backend.report.ai;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Python AI 서버 호출 설정.
 *
 * @param client         sample(고정 샘플 응답) 또는 http(실제 호출)
 * @param baseUrl        Python 서버 주소. http일 때 필수
 * @param internalToken  서버 간 인증 토큰. http일 때 필수, 로그에 남기지 않음
 * @param connectTimeout 연결 제한 시간
 * @param readTimeout    응답 제한 시간. Python 내부 제한보다 길게 둠
 * @param maxRetries     retryable=true 오류일 때 재시도 횟수
 */
@ConfigurationProperties("chwichi.ai")
public record AiProperties(String client, String baseUrl, String internalToken, Duration connectTimeout,
		Duration readTimeout, int maxRetries) {

	/** 로그·예외 메시지에 토큰이 찍히지 않도록 가림 */
	@Override
	public String toString() {
		return "AiProperties[client=" + client + ", baseUrl=" + baseUrl + ", internalToken=****, connectTimeout="
				+ connectTimeout + ", readTimeout=" + readTimeout + ", maxRetries=" + maxRetries + "]";
	}
}
