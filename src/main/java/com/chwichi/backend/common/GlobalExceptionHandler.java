package com.chwichi.backend.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import com.chwichi.backend.report.ai.AiClientException;

@RestControllerAdvice
public class GlobalExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	@ExceptionHandler(ApiException.class)
	ResponseEntity<ErrorResponse> handleApi(ApiException e) {
		return ResponseEntity.status(e.getStatus()).body(new ErrorResponse(e.getCode(), e.getMessage()));
	}

	/** 잘못된 평가 값(HIGH·MID·LOW·null 외), 깨진 JSON, 본문 누락 */
	@ExceptionHandler(HttpMessageNotReadableException.class)
	ResponseEntity<ErrorResponse> handleUnreadable(HttpMessageNotReadableException e) {
		return ResponseEntity.badRequest()
				.body(new ErrorResponse("INVALID_INPUT", "요청 본문이 올바르지 않습니다."));
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
		return ResponseEntity.badRequest()
				.body(new ErrorResponse("INVALID_INPUT", "경로 값이 올바르지 않습니다."));
	}

	/** Python 호출 실패. 원인은 로그로 구분하고, 클라이언트에는 내부 내용을 노출하지 않음 */
	@ExceptionHandler(AiClientException.class)
	ResponseEntity<ErrorResponse> handleAi(AiClientException e) {
		log.error("Python 호출 실패 kind={} upstreamCode={} message={}", e.getKind(), e.getUpstreamCode(),
				e.getMessage());
		return ResponseEntity.status(e.getKind().status())
				.body(new ErrorResponse(e.getKind().code(), "레포트를 만들지 못했어요. 잠시 후 다시 시도해 주세요."));
	}

	/** DB 연결 실패. 내부 오류 내용은 로그에만 남기고 응답에는 노출하지 않음 */
	@ExceptionHandler({ CannotCreateTransactionException.class, DataAccessResourceFailureException.class })
	ResponseEntity<ErrorResponse> handleDbUnavailable(Exception e) {
		log.error("DB 연결 실패", e);
		return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
				.body(new ErrorResponse("DB_UNAVAILABLE", "잠시 후 다시 시도해 주세요."));
	}
}
