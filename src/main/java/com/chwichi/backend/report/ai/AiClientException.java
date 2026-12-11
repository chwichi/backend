package com.chwichi.backend.report.ai;

import org.springframework.http.HttpStatus;

import lombok.Getter;

/** Python 호출 실패. kind로 원인을 구분하고, 클라이언트 응답 상태·코드로 변환함 */
@Getter
public class AiClientException extends RuntimeException {

	public enum Kind {
		/** Python 400: 우리가 보낸 요청이 계약과 다름 */
		REJECTED(HttpStatus.INTERNAL_SERVER_ERROR, "AI_REQUEST_REJECTED"),
		/** Python 401: 서버 간 토큰 설정 오류 */
		AUTH_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "AI_AUTH_FAILED"),
		/** retryable=true 오류가 재시도 후에도 계속됨 */
		TEMPORARY(HttpStatus.SERVICE_UNAVAILABLE, "AI_TEMPORARY_FAILURE"),
		/** retryable=false 서버 오류 */
		FAILED(HttpStatus.BAD_GATEWAY, "AI_FAILED"),
		/** Spring 쪽 응답 대기 시간 초과 */
		TIMEOUT(HttpStatus.GATEWAY_TIMEOUT, "AI_TIMEOUT"),
		/** 연결 실패 (서버 꺼짐·주소 오류) */
		UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "AI_UNAVAILABLE"),
		/** 응답 형식이 계약과 다름 */
		BAD_RESPONSE(HttpStatus.BAD_GATEWAY, "AI_BAD_RESPONSE");

		private final HttpStatus status;
		private final String code;

		Kind(HttpStatus status, String code) {
			this.status = status;
			this.code = code;
		}

		public HttpStatus status() {
			return status;
		}

		public String code() {
			return code;
		}
	}

	private final Kind kind;
	/** Python이 준 오류 코드 (없으면 null) */
	private final String upstreamCode;

	public AiClientException(Kind kind, String upstreamCode, String message, Throwable cause) {
		super(message, cause);
		this.kind = kind;
		this.upstreamCode = upstreamCode;
	}

	public AiClientException(Kind kind, String upstreamCode, String message) {
		this(kind, upstreamCode, message, null);
	}
}
