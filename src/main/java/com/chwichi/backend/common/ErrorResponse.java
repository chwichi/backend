package com.chwichi.backend.common;

/** 클라이언트용 공통 오류 형식 */
public record ErrorResponse(String code, String message) {
}
