package com.chwichi.backend.report;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.chwichi.backend.common.ApiException;
import com.chwichi.backend.rating.RatedItem;
import com.chwichi.backend.rating.RatingRepository;
import com.chwichi.backend.report.ai.AiReportRequest;

import lombok.RequiredArgsConstructor;

/** 회원의 현재 평가로 Python 요청을 조립함 (W02-1-1 1절: 입력 조립은 Spring 책임) */
@Component
@RequiredArgsConstructor
public class ReportRequestFactory {

	private final RatingRepository ratingRepository;

	@Transactional(readOnly = true)
	public AiReportRequest createBasic(long memberId, String requestId) {
		List<RatedItem> rated = ratingRepository.findRatedItems(memberId);
		if (rated.isEmpty()) {
			// 평가 0개는 Python을 부르지 않고 Spring에서 차단 (정책표 R02)
			throw new ApiException(HttpStatus.BAD_REQUEST, "REPORT_NO_RATINGS", "평가한 항목이 하나 이상 필요합니다.");
		}
		List<AiReportRequest.Item> items = rated.stream()
				.map(r -> new AiReportRequest.Item(r.itemCode(), r.itemName(), r.categoryCode(), r.categoryName(),
						r.rating()))
				.toList();
		// 1차는 기본 카탈로그 한 버전만 사용하므로 첫 항목의 버전을 기록용으로 사용
		return new AiReportRequest(requestId, "BASIC", rated.get(0).catalogVersion(), items);
	}

	public static String newCheckRequestId() {
		return "chk_" + UUID.randomUUID().toString().replace("-", "");
	}
}
