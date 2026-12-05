package com.chwichi.backend.report.ai;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

import org.springframework.core.io.ClassPathResource;

import tools.jackson.databind.json.JsonMapper;

/**
 * Python 서버 없이 쓰는 고정 샘플 응답 (가현 W02-4-2a 4절 예시 기반).
 * 요청 내용을 분석하지 않으며 requestId만 맞춰 돌려줌. 점수·설명은 통신 검증용 값임.
 */
public class SampleAiReportClient implements AiReportClient {

	static final String SAMPLE_PATH = "ai/sample-basic-report.json";

	private final AiReportResponse sample;

	public SampleAiReportClient(JsonMapper jsonMapper) {
		try (InputStream in = new ClassPathResource(SAMPLE_PATH).getInputStream()) {
			this.sample = jsonMapper.readValue(in, AiReportResponse.class);
		} catch (IOException e) {
			throw new UncheckedIOException("샘플 응답 파일을 읽을 수 없습니다: " + SAMPLE_PATH, e);
		}
	}

	@Override
	public AiReportResponse requestBasicReport(AiReportRequest request) {
		return sample.withRequestId(request.requestId());
	}
}
