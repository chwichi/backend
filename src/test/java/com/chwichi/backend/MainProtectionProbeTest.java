package com.chwichi.backend;

import static org.junit.jupiter.api.Assertions.fail;

import org.junit.jupiter.api.Test;

/** main 병합 차단 확인용. 병합하지 않음 */
class MainProtectionProbeTest {

	@Test
	void alwaysFails() {
		fail("main 병합 차단 확인용 실패");
	}
}
