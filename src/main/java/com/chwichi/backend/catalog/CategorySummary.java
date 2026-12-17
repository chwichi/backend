package com.chwichi.backend.catalog;

/** 카테고리 목록 응답. code는 카테고리 고유 코드(화면 아이콘 매핑용), ratedCount는 현재 회원이 평가(null 제외)한 항목 수 */
public record CategorySummary(Long id, String code, String name, long totalCount, long ratedCount) {
}
