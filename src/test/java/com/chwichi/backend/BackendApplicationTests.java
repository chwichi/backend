package com.chwichi.backend;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(properties = {
		// 접속 정보는 컨테이너가 제공하므로 자리표시자만 채움
		"POSTGRES_HOST=unused", "POSTGRES_PORT=0", "POSTGRES_DB=unused",
		"POSTGRES_USER=unused", "POSTGRES_PASSWORD=unused" })
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("dev")
class BackendApplicationTests {

	@Test
	void contextLoads() {
	}

}
