package com.chwichi.backend.catalog;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.chwichi.backend.common.ApiException;
import com.chwichi.backend.rating.Rating;
import com.chwichi.backend.rating.RatingRepository;
import com.chwichi.backend.rating.RatingValue;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CatalogService {

	private final CategoryRepository categoryRepository;
	private final ItemRepository itemRepository;
	private final RatingRepository ratingRepository;

	public List<CategorySummary> getCategories(long memberId) {
		return categoryRepository.findSummaries(memberId);
	}

	public List<ItemWithRating> getItems(long categoryId, long memberId) {
		if (!categoryRepository.existsById(categoryId)) {
			throw ApiException.notFound("CATEGORY_NOT_FOUND", "카테고리를 찾을 수 없습니다.");
		}
		List<Item> items = itemRepository.findByCategoryIdAndActiveTrueOrderById(categoryId);
		// 메모만 있고 평가가 없는 행도 있으므로 평가값이 null이어도 행을 그대로 사용
		Map<Long, Rating> ratings = ratingRepository
				.findByIdMemberIdAndIdItemIdIn(memberId, items.stream().map(Item::getId).toList())
				.stream()
				.collect(Collectors.toMap(r -> r.getId().getItemId(), Function.identity()));
		return items.stream()
				.map(item -> {
					Rating rating = ratings.get(item.getId());
					return new ItemWithRating(item.getCode(), item.getName(),
							rating == null ? null : rating.getRating(),
							rating == null ? null : rating.getMemo());
				})
				.toList();
	}

	/** itemId는 DB id가 아니라 기본 항목 code. memo는 없으면 null */
	public record ItemWithRating(String itemId, String name, RatingValue rating, String memo) {
	}
}
