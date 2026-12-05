package com.chwichi.backend.report.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import com.chwichi.backend.rating.RatingValue;
import com.chwichi.backend.report.ai.AiClientException.Kind;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * W02-4-1 12/2: Spring→Python HTTP 호출·서버 간 인증·오류 처리.
 * Python 서버 대신 테스트 안에서 JDK 내장 HTTP 서버를 띄워 실제 HTTP로 응답을 흉내 냄.
 */
class HttpAiReportClientTest {

	private static final String TOKEN = "test-internal-token";
	private static final Duration READ_TIMEOUT = Duration.ofMillis(800);

	private HttpServer server;
	private final Queue<FakeResponse> responses = new ConcurrentLinkedQueue<>();
	private final List<ReceivedRequest> received = new CopyOnWriteArrayList<>();
	private HttpAiReportClient client;

	record FakeResponse(int status, String body, long delayMillis) {
	}

	record ReceivedRequest(String method, String path, String token, String body) {
	}

	@BeforeEach
	void startFakePython() throws IOException {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", this::handle);
		server.start();
		client = clientFor("http://127.0.0.1:" + server.getAddress().getPort());
	}

	@AfterEach
	void stopFakePython() {
		server.stop(0);
	}

	private void handle(HttpExchange exchange) throws IOException {
		String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
		received.add(new ReceivedRequest(exchange.getRequestMethod(), exchange.getRequestURI().getPath(),
				exchange.getRequestHeaders().getFirst("X-Internal-Token"), body));
		FakeResponse response = responses.poll();
		if (response == null) {
			response = new FakeResponse(500, "{}", 0);
		}
		if (response.delayMillis() > 0) {
			try {
				Thread.sleep(response.delayMillis());
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
		byte[] bytes = response.body().getBytes(StandardCharsets.UTF_8);
		exchange.getResponseHeaders().add("Content-Type", "application/json");
		try {
			exchange.sendResponseHeaders(response.status(), bytes.length);
			try (OutputStream out = exchange.getResponseBody()) {
				out.write(bytes);
			}
		} catch (IOException ignored) {
			// 클라이언트가 시간 초과로 먼저 끊은 경우
		}
	}

	private static HttpAiReportClient clientFor(String baseUrl) {
		AiProperties properties = new AiProperties("http", baseUrl, TOKEN, Duration.ofSeconds(1), READ_TIMEOUT, 1);
		return HttpAiReportClient.create(RestClient.builder(), properties);
	}

	private static AiReportRequest request() {
		return new AiReportRequest("chk_test_001", "BASIC", "sample-v1", List.of(
				new AiReportRequest.Item("ACT-001", "소설 읽기", "C-ACT", "창작·감상 활동", RatingValue.HIGH)));
	}

	private static String successBody(String requestId) {
		return """
				{"requestId":"%s","status":"SUCCEEDED",
				 "categoryScores":[{"categoryId":"C-ACT","category":"창작·감상 활동","ratedCount":1,"score":100}],
				 "analysis":{"summary":"샘플","highlights":[{"text":"샘플","evidenceItemIds":["ACT-001"]}]},
				 "meta":{"isSample":true,"model":null,"promptVersion":null,"usage":{"inputTokens":0,"outputTokens":0}}}
				""".formatted(requestId);
	}

	private static String errorBody(String code, boolean retryable) {
		return """
				{"requestId":"chk_test_001","error":{"code":"%s","message":"오류","retryable":%s}}
				""".formatted(code, retryable);
	}

	private void respond(int status, String body) {
		responses.add(new FakeResponse(status, body, 0));
	}

	@Test
	void 정상_응답을_받고_토큰_헤더와_계약_경로로_보낸다() {
		respond(200, successBody("chk_test_001"));

		AiReportResponse response = client.requestBasicReport(request());

		assertThat(response.requestId()).isEqualTo("chk_test_001");
		assertThat(response.meta().isSample()).isTrue();
		assertThat(response.meta().usage().inputTokens()).isZero();
		assertThat(received).singleElement().satisfies(r -> {
			assertThat(r.method()).isEqualTo("POST");
			assertThat(r.path()).isEqualTo("/internal/v1/reports/basic");
			assertThat(r.token()).isEqualTo(TOKEN);
			assertThat(r.body()).contains("\"itemId\":\"ACT-001\"", "\"categoryId\":\"C-ACT\"", "\"rating\":\"HIGH\"")
					.doesNotContain("memo", "isCustom");
		});
	}

	@Test
	void 입력_오류_400은_재시도하지_않는다() {
		respond(400, errorBody("INVALID_INPUT", false));

		assertFailure(Kind.REJECTED, "INVALID_INPUT");
		assertThat(received).hasSize(1);
	}

	@Test
	void 인증_오류_401은_재시도하지_않는다() {
		respond(401, errorBody("UNAUTHORIZED", false));

		assertFailure(Kind.AUTH_FAILED, "UNAUTHORIZED");
		assertThat(received).hasSize(1);
	}

	@Test
	void 재시도_가능한_504는_한_번_재시도해_성공한다() {
		respond(504, errorBody("LLM_TIMEOUT", true));
		respond(200, successBody("chk_test_001"));

		assertThat(client.requestBasicReport(request()).status()).isEqualTo("SUCCEEDED");
		assertThat(received).hasSize(2);
	}

	@Test
	void 재시도_후에도_504면_일시_실패로_끝난다() {
		respond(504, errorBody("LLM_TIMEOUT", true));
		respond(504, errorBody("LLM_TIMEOUT", true));

		assertFailure(Kind.TEMPORARY, "LLM_TIMEOUT");
		assertThat(received).hasSize(2);
	}

	@Test
	void 재시도_불가_500은_바로_실패한다() {
		respond(500, errorBody("INTERNAL_ERROR", false));

		assertFailure(Kind.FAILED, "INTERNAL_ERROR");
		assertThat(received).hasSize(1);
	}

	@Test
	void Spring_대기_시간을_넘기면_시간_초과로_끝나고_재시도하지_않는다() {
		responses.add(new FakeResponse(200, successBody("chk_test_001"), READ_TIMEOUT.toMillis() + 1500));

		assertFailure(Kind.TIMEOUT, null);
		assertThat(received).hasSize(1);
	}

	@Test
	void 서버가_꺼져_있으면_연결_실패() throws IOException {
		int closedPort;
		try (ServerSocket socket = new ServerSocket(0)) {
			closedPort = socket.getLocalPort();
		}
		HttpAiReportClient offline = clientFor("http://127.0.0.1:" + closedPort);

		assertThatThrownBy(() -> offline.requestBasicReport(request()))
				.isInstanceOfSatisfying(AiClientException.class, e -> assertThat(e.getKind()).isEqualTo(Kind.UNAVAILABLE));
	}

	@Test
	void 정상_상태인데_JSON이_깨지면_응답_형식_오류() {
		respond(200, "{not json");

		assertFailure(Kind.BAD_RESPONSE, null);
	}

	@Test
	void requestId가_다르면_응답_형식_오류() {
		respond(200, successBody("other-request"));

		assertFailure(Kind.BAD_RESPONSE, null);
	}

	@Test
	void 계약_형식이_아닌_오류_본문은_응답_형식_오류() {
		respond(502, "<html>Bad Gateway</html>");

		assertFailure(Kind.BAD_RESPONSE, null);
		assertThat(received).hasSize(1);
	}

	@Test
	void 주소나_토큰이_없으면_기동_시_실패한다() {
		AiProperties noToken = new AiProperties("http", "http://127.0.0.1:1", " ", Duration.ofSeconds(1),
				READ_TIMEOUT, 1);

		assertThatThrownBy(() -> HttpAiReportClient.create(RestClient.builder(), noToken))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageNotContaining(TOKEN);
	}

	private void assertFailure(Kind kind, String upstreamCode) {
		assertThatThrownBy(() -> client.requestBasicReport(request()))
				.isInstanceOfSatisfying(AiClientException.class, e -> {
					assertThat(e.getKind()).isEqualTo(kind);
					assertThat(e.getUpstreamCode()).isEqualTo(upstreamCode);
				});
	}
}
