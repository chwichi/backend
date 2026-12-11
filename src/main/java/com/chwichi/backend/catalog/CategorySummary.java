package com.chwichi.backend.catalog;

/** 카테고리 목록 응답. ratedCount는 현재 회원이 평가(null 제외)한 항목 수 */
public record CategorySummary(Long id, String name, long totalCount, long ratedCount) {
}
