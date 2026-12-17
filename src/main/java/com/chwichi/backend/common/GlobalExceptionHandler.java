package com.chwichi.backend.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.TransientDataAccessException;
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

	/**
	 * DB 연결 실패, 연결 대기 시간 초과, 잠금 충돌 같은 일시적 실패. 잠시 뒤 다시 시도하면 될 수 있음.
	 * 내부 오류 내용은 로그에만 남기고 응답에는 노출하지 않음
	 */
	@ExceptionHandler({ CannotCreateTransactionException.class, DataAccessResourceFailureException.class,
			TransientDataAccessException.class })
	ResponseEntity<ErrorResponse> handleDbUnavailable(Exception e) {
		log.error("DB 연결 실패", e);
		return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
				.body(new ErrorResponse("DB_UNAVAILABLE", "잠시 후 다시 시도해 주세요."));
	}

	/**
	 * 위에서 다루지 않은 모든 예외. 응답 형식을 항상 ErrorResponse로 통일함.
	 * 스프링이 만든 요청 오류(405 메서드 불가, 415 형식 불가, 404 없는 경로 등)는 원래 상태를 유지하고,
	 * 그 밖의 예상 못 한 오류는 원인을 로그에만 남기고 500으로 응답함
	 */
	@ExceptionHandler(Exception.class)
	ResponseEntity<ErrorResponse> handleOthers(Exception e) {
		if (e instanceof org.springframework.web.ErrorResponse framework
				&& framework.getStatusCode().is4xxClientError()) {
			HttpStatus status = HttpStatus.valueOf(framework.getStatusCode().value());
			return ResponseEntity.status(status).headers(framework.getHeaders())
					.body(new ErrorResponse(codeOf(status), messageOf(status)));
		}
		log.error("처리하지 못한 오류", e);
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
				.body(new ErrorResponse("INTERNAL_ERROR", "문제가 생겼어요. 잠시 후 다시 시도해 주세요."));
	}

	private static String codeOf(HttpStatus status) {
		return switch (status) {
			case BAD_REQUEST -> "INVALID_INPUT";
			case NOT_FOUND -> "NOT_FOUND";
			case METHOD_NOT_ALLOWED -> "METHOD_NOT_ALLOWED";
			case NOT_ACCEPTABLE -> "NOT_ACCEPTABLE";
			case UNSUPPORTED_MEDIA_TYPE -> "UNSUPPORTED_MEDIA_TYPE";
			default -> "REQUEST_ERROR";
		};
	}

	private static String messageOf(HttpStatus status) {
		return switch (status) {
			case BAD_REQUEST -> "요청이 올바르지 않습니다.";
			case NOT_FOUND -> "찾을 수 없는 주소입니다.";
			case METHOD_NOT_ALLOWED -> "지원하지 않는 요청 방식입니다.";
			case NOT_ACCEPTABLE -> "지원하지 않는 응답 형식입니다.";
			case UNSUPPORTED_MEDIA_TYPE -> "지원하지 않는 요청 형식입니다.";
			default -> "요청을 처리할 수 없습니다.";
		};
	}
}
