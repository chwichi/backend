package com.chwichi.backend.member;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.chwichi.backend.common.ApiException;

/**
 * 현재 요청의 회원 ID.
 * 로그인(W04-1-1) 전에는 설정값(chwichi.dev.member-id)의 고정 회원만 사용함.
 * 설정이 없으면(기본) 회원을 알 수 없으므로 401을 던져, 로그인 없이 누군가의 데이터로 동작하지 않게 함.
 * 소셜 로그인 구현 시 세션의 회원 ID로 교체하고 이 설정은 제거함.
 */
@Component
public class CurrentMember {

	private final Long devMemberId;

	public CurrentMember(@Value("${chwichi.dev.member-id:}") String devMemberId) {
		this.devMemberId = devMemberId == null || devMemberId.isBlank() ? null : Long.valueOf(devMemberId.strip());
	}

	public long id() {
		if (devMemberId == null) {
			throw ApiException.unauthorized("UNAUTHENTICATED", "로그인이 필요합니다.");
		}
		return devMemberId;
	}
}
