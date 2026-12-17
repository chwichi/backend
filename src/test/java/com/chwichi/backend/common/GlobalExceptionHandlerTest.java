package com.chwichi.backend.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** 예상 못 한 오류도 항상 ErrorResponse 형식이고, 내부 내용은 응답에 새지 않는지 확인 */
class GlobalExceptionHandlerTest {

	private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

	@Test
	void 예상_못_한_예외는_내부_내용_없이_500이다() {
		ResponseEntity<ErrorResponse> response = handler
				.handleOthers(new IllegalStateException("비밀 내부 사정 jdbc:postgresql://db"));

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
		assertThat(response.getBody().code()).isEqualTo("INTERNAL_ERROR");
		assertThat(response.getBody().message()).doesNotContain("비밀").doesNotContain("jdbc");
	}

	@Test
	void DB_제약_위반도_내부_내용_없이_500이다() {
		ResponseEntity<ErrorResponse> response = handler.handleOthers(
				new DataIntegrityViolationException("violates foreign key constraint \"rating_member_id_fkey\""));

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
		assertThat(response.getBody().message()).doesNotContain("rating_member_id_fkey");
	}

	@Test
	void 잠금_충돌_같은_일시적_DB_실패는_503이다() {
		ResponseEntity<ErrorResponse> response = handler
				.handleDbUnavailable(new CannotAcquireLockException("lock timeout"));

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
		assertThat(response.getBody().code()).isEqualTo("DB_UNAVAILABLE");
	}

	@Test
	void 서비스_기준_시간대는_한국이다() {
		Clock clock = new TimeConfig().serviceClock();

		assertThat(clock.getZone()).isEqualTo(ZoneId.of("Asia/Seoul"));
	}
}
