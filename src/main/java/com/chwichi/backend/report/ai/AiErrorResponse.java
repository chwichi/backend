package com.chwichi.backend.report.ai;

/** Python 오류 응답. 중첩 형식 {requestId, error:{code, message, retryable}} (W02-4-1 12/2 제안) */
public record AiErrorResponse(String requestId, Error error) {

	public record Error(String code, String message, Boolean retryable) {
	}
}
