package com.chwichi.backend.report.ai;

import java.util.List;

import com.chwichi.backend.rating.RatingValue;

/**
 * Spring → Python 기본 레포트 요청 (W02-1-1 4-1절 A안).
 * 미평가(null) 항목과 메모는 담지 않음. 사용자 커스텀 제외로 isCustom 없음 (W02-4-1 12/2 제안).
 */
public record AiReportRequest(String requestId, String reportType, String catalogVersion, List<Item> items) {

	public record Item(String itemId, String name, String categoryId, String category, RatingValue rating) {
	}
}
