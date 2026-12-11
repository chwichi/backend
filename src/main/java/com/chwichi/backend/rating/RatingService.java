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

	private final ItemRepository itemRepository;
	private final RatingRepository ratingRepository;

	/** rating이 null이면 평가 해제(미평가). 메모는 건드리지 않음 */
	@Transactional
	public void saveRating(long memberId, String itemCode, RatingValue rating) {
		Item item = itemRepository.findByCodeAndActiveTrue(itemCode)
				.orElseThrow(() -> ApiException.notFound("ITEM_NOT_FOUND", "항목을 찾을 수 없습니다."));
		ratingRepository.upsertRating(memberId, item.getId(), rating == null ? null : rating.name());
	}
}
