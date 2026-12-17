package com.chwichi.backend.report;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.chwichi.backend.member.CurrentMember;
import com.chwichi.backend.report.ai.AiReportClient;
import com.chwichi.backend.report.ai.AiReportRequest;
import com.chwichi.backend.report.ai.AiReportResponse;

import lombok.RequiredArgsConstructor;

/**
 * W02-4-1 Spring→Python 연결 확인용 개발 API. DB 저장·코인 처리 없이 보낸 요청과 받은 응답만 보여줌.
 * 실제 레포트 생성(POST /api/reports, 202 + 상태 조회)과 별개이며 dev 프로파일이고 chwichi.dev.report-check-enabled=true일 때만 등록됨.
 */
@RestController
@RequestMapping("/api/dev")
@RequiredArgsConstructor
@Profile("dev")
@ConditionalOnProperty(name = "chwichi.dev.report-check-enabled", havingValue = "true")
public class DevReportCheckController {

	private final ReportRequestFactory reportRequestFactory;
	private final AiReportClient aiReportClient;
	private final CurrentMember currentMember;

	@PostMapping("/report-check")
	public ReportCheckResult check() {
		AiReportRequest request = reportRequestFactory.createBasic(currentMember.id(),
				ReportRequestFactory.newCheckRequestId());
		AiReportResponse response = aiReportClient.requestBasicReport(request);
		return new ReportCheckResult(request, response);
	}

	public record ReportCheckResult(AiReportRequest sentRequest, AiReportResponse receivedResponse) {
	}
}
