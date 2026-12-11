package com.chwichi.backend.report.ai;

/** Python 기본 레포트 호출. 실패는 AiClientException으로 구분해 던짐 */
public interface AiReportClient {

	AiReportResponse requestBasicReport(AiReportRequest request);
}
