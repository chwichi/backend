package com.chwichi.backend.report.ai;

import java.util.List;

/**
 * Python → Spring 기본 레포트 정상 응답. 출력 필드는 가안이며 W02-3-2a·W02-4-2a 합의로 확정.
 * meta.usage: 0 = 모델 미호출, null = 사용량 확인 불가 (W02-4-1 12/2 제안).
 */
public record AiReportResponse(String requestId, String status, List<CategoryScore> categoryScores,
		Analysis analysis, Meta meta) {

	public record CategoryScore(String categoryId, String category, Integer ratedCount, Double score) {
	}

	public record Analysis(String summary, List<Highlight> highlights) {
	}

	public record Highlight(String text, List<String> evidenceItemIds) {
	}

	public record Meta(Boolean isSample, String model, String promptVersion, Usage usage) {
	}

	public record Usage(Integer inputTokens, Integer outputTokens) {
	}

	public AiReportResponse withRequestId(String newRequestId) {
		return new AiReportResponse(newRequestId, status, categoryScores, analysis, meta);
	}
}
