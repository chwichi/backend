package com.chwichi.backend.rating;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.chwichi.backend.catalog.Item;
import com.chwichi.backend.catalog.ItemRepository;
import com.chwichi.backend.common.ApiException;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RatingService {

	/**
	 * 메모 최대 글자 수. 시안 기준 20자이며 확정 전(W02-2-1a 미결 CHK-12, 테스트 TC-CHK-12-01).
	 * 바꿀 때는 이 값과 프런트 상수(MEMO_MAX_LENGTH)를 함께 바꿈. 이모지 하나는 1자로 셈
	 */
	public static final int MEMO_MAX_LENGTH = 20;

	private final ItemRepository itemRepository;
	private final RatingRepository ratingRepository;

	/** rating이 null이면 평가 해제(미평가). 메모는 건드리지 않음 */
	@Transactional
	public void saveRating(long memberId, String itemCode, RatingValue rating) {
		Item item = findItem(itemCode);
		ratingRepository.upsertRating(memberId, item.getId(), rating == null ? null : rating.name());
	}

	/**
	 * 메모 저장. 평가값·평가 시각은 건드리지 않음. 앞뒤 공백은 지우고, 비어 있으면 메모를 지움.
	 * 저장된(정리된) 메모를 돌려줌. 메모를 지울 때 평가 행이 없으면 새로 만들지 않음
	 */
	@Transactional
	public String saveMemo(long memberId, String itemCode, String rawMemo) {
		// 형식·길이를 먼저 확인해서, 잘못된 메모는 항목 조회 없이 바로 400으로 거절함
		String memo = normalizeMemo(rawMemo);
		Item item = findItem(itemCode);
		if (memo == null) {
			ratingRepository.clearMemo(memberId, item.getId());
		} else {
			ratingRepository.upsertMemo(memberId, item.getId(), memo);
		}
		return memo;
	}

	static String normalizeMemo(String raw) {
		if (raw == null) {
			return null;
		}
		String memo = raw.strip();
		if (memo.isEmpty()) {
			return null;
		}
		// 아주 긴 입력은 글자 수를 세기 전에 바로 거절(20글자는 UTF-16으로 최대 40칸)
		if (memo.length() > MEMO_MAX_LENGTH * 2) {
			throw tooLong();
		}
		// 줄바꿈·탭·제어 문자(NUL 포함), 줄 구분 문자(U+2028·2029), 짝 없는 서로게이트는 저장하지 않음
		boolean invalid = memo.codePoints().anyMatch(
				cp -> Character.isISOControl(cp) || cp == 0x2028 || cp == 0x2029 || (cp >= 0xD800 && cp <= 0xDFFF));
		if (invalid) {
			throw ApiException.badRequest("INVALID_INPUT", "메모에 사용할 수 없는 문자가 있어요. 한 줄 글자만 입력해 주세요.");
		}
		if (memo.codePointCount(0, memo.length()) > MEMO_MAX_LENGTH) {
			throw tooLong();
		}
		return memo;
	}

	private static ApiException tooLong() {
		return ApiException.badRequest("MEMO_TOO_LONG", "메모는 " + MEMO_MAX_LENGTH + "자까지 입력할 수 있어요.");
	}

	private Item findItem(String itemCode) {
		return itemRepository.findByCodeAndActiveTrue(itemCode)
				.orElseThrow(() -> ApiException.notFound("ITEM_NOT_FOUND", "항목을 찾을 수 없습니다."));
	}
}
