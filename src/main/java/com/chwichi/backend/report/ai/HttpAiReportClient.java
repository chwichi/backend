package com.chwichi.backend.report.ai;

import java.net.ConnectException;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.util.StringUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.chwichi.backend.report.ai.AiClientException.Kind;

/**
 * Python 기본 레포트 API를 HTTP로 호출함.
 * - 헤더 X-Internal-Token으로 서버 간 인증 (토큰 값은 로그에 남기지 않음)
 * - retryable=true 오류만 maxRetries번 재시도. Spring 쪽 시간 초과는 재시도하지 않음
 *   (Python이 계속 처리 중일 수 있어 LLM 비용이 중복될 수 있음, 정책표 G05 확정 후 재검토)
 */
public class HttpAiReportClient implements AiReportClient {

	static final String TOKEN_HEADER = "X-Internal-Token";
	static final String BASIC_REPORT_PATH = "/internal/v1/reports/basic";

	private static final Logger log = LoggerFactory.getLogger(HttpAiReportClient.class);

	private final RestClient restClient;
	private final int maxRetries;

	HttpAiReportClient(RestClient restClient, int maxRetries) {
		this.restClient = restClient;
		this.maxRetries = maxRetries;
	}

	/** 설정값으로 클라이언트를 만듦. 주소·토큰이 없으면 기동 시점에 실패시킴 */
	public static HttpAiReportClient create(RestClient.Builder builder, AiProperties properties) {
		if (!StringUtils.hasText(properties.baseUrl()) || !StringUtils.hasText(properties.internalToken())) {
			throw new IllegalStateException(
					"chwichi.ai.client=http이면 AI_BASE_URL과 AI_INTERNAL_TOKEN 환경변수가 필요합니다.");
		}
		HttpClient httpClient = HttpClient.newBuilder()
				.connectTimeout(properties.connectTimeout())
				.build();
		JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
		requestFactory.setReadTimeout(properties.readTimeout());
		RestClient restClient = builder
				.baseUrl(properties.baseUrl())
				.requestFactory(requestFactory)
				.defaultHeader(TOKEN_HEADER, properties.internalToken())
				.build();
		return new HttpAiReportClient(restClient, properties.maxRetries());
	}

	@Override
	public AiReportResponse requestBasicReport(AiReportRequest request) {
		int attempt = 0;
		while (true) {
			attempt++;
			AiClientException failure;
			try {
				return callOnce(request);
			} catch (AiClientException e) {
				failure = e;
			}
			boolean retryable = failure.getKind() == Kind.TEMPORARY;
			log.warn("Python 호출 실패 requestId={} attempt={} kind={} upstreamCode={}",
					request.requestId(), attempt, failure.getKind(), failure.getUpstreamCode());
			if (!retryable || attempt > maxRetries) {
				throw failure;
			}
		}
	}

	private AiReportResponse callOnce(AiReportRequest request) {
		try {
			return restClient.post()
					.uri(BASIC_REPORT_PATH)
					.contentType(MediaType.APPLICATION_JSON)
					.body(request)
					.exchange((req, response) -> {
						HttpStatusCode status = response.getStatusCode();
						if (status.is2xxSuccessful()) {
							return readSuccess(request, response.bodyTo(AiReportResponse.class));
						}
						AiErrorResponse error = readErrorQuietly(response);
						throw toFailure(status, error);
					});
		} catch (AiClientException e) {
			throw e;
		} catch (ResourceAccessException e) {
			throw toNetworkFailure(e);
		} catch (RestClientException | HttpMessageNotReadableException e) {
			// 정상 응답 본문을 JSON으로 읽지 못함
			throw new AiClientException(Kind.BAD_RESPONSE, null, "Python 응답 형식 오류", e);
		}
	}

	private static AiReportResponse readSuccess(AiReportRequest request, AiReportResponse body) {
		if (body == null || !request.requestId().equals(body.requestId())) {
			throw new AiClientException(Kind.BAD_RESPONSE, null, "Python 응답의 requestId가 요청과 다름");
		}
		return body;
	}

	private static AiErrorResponse readErrorQuietly(RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse response) {
		try {
			return response.bodyTo(AiErrorResponse.class);
		} catch (RuntimeException e) {
			return null;
		}
	}

	private static AiClientException toFailure(HttpStatusCode status, AiErrorResponse body) {
		AiErrorResponse.Error error = body == null ? null : body.error();
		String code = error == null ? null : error.code();
		String message = "Python 오류 응답 HTTP " + status.value();
		if (status.value() == 400) {
			return new AiClientException(Kind.REJECTED, code, message);
		}
		if (status.value() == 401) {
			return new AiClientException(Kind.AUTH_FAILED, code, message);
		}
		if (error != null && Boolean.TRUE.equals(error.retryable())) {
			return new AiClientException(Kind.TEMPORARY, code, message);
		}
		if (error == null) {
			// 계약 형식이 아닌 오류 본문 (프록시 오류 페이지 등)
			return new AiClientException(Kind.BAD_RESPONSE, null, message);
		}
		return new AiClientException(Kind.FAILED, code, message);
	}

	private static AiClientException toNetworkFailure(ResourceAccessException e) {
		for (Throwable t = e; t != null; t = t.getCause()) {
			if (t instanceof HttpConnectTimeoutException || t instanceof ConnectException) {
				return new AiClientException(Kind.UNAVAILABLE, null, "Python 서버에 연결할 수 없음", e);
			}
			if (t instanceof HttpTimeoutException) {
				return new AiClientException(Kind.TIMEOUT, null, "Python 응답 대기 시간 초과", e);
			}
		}
		return new AiClientException(Kind.UNAVAILABLE, null, "Python 서버 통신 오류", e);
	}
}
