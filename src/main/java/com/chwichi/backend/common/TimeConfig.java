package com.chwichi.backend.common;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 서비스의 "오늘"은 한국 시간 기준. 일일 퀘스트 날짜 같은 하루 단위 계산은 이 Clock으로만 함
 * (DB 시각은 timestamptz라 시간대와 무관하고, 날짜 경계만 여기서 정함).
 */
@Configuration(proxyBeanMethods = false)
public class TimeConfig {

	public static final ZoneId SERVICE_ZONE = ZoneId.of("Asia/Seoul");

	@Bean
	Clock serviceClock() {
		return Clock.system(SERVICE_ZONE);
	}
}
