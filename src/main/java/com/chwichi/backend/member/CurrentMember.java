package com.chwichi.backend.member;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 현재 요청의 회원 ID.
 * W02-4-1 연결 검증 단계에서는 로그인이 없어 설정값의 고정 테스트 회원을 반환함.
 * 소셜 로그인 구현(W04-1-1) 시 세션의 회원 ID로 교체하고, 이 설정은 제거함.
 */
@Component
public class CurrentMember {

	private final long devMemberId;

	public CurrentMember(@Value("${chwichi.dev.member-id}") long devMemberId) {
		this.devMemberId = devMemberId;
	}

	public long id() {
		return devMemberId;
	}
}
