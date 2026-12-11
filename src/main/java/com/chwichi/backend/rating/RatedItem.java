package com.chwichi.backend.rating;

/** 회원이 평가(null 제외)한 항목과 카테고리 정보. 메모는 포함하지 않음 */
public record RatedItem(String itemCode, String itemName, String categoryCode, String categoryName,
		RatingValue rating, String catalogVersion) {
}
