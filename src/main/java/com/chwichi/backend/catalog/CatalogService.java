package com.chwichi.backend.catalog;

import java.util.List;
import java.util.Map;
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
		Map<Long, RatingValue> ratings = ratingRepository
				.findByIdMemberIdAndIdItemIdIn(memberId, items.stream().map(Item::getId).toList())
				.stream()
				.filter(r -> r.getRating() != null)
				.collect(Collectors.toMap(r -> r.getId().getItemId(), Rating::getRating));
		return items.stream()
				.map(item -> new ItemWithRating(item.getCode(), item.getName(), ratings.get(item.getId())))
				.toList();
	}

	/** itemId는 DB id가 아니라 기본 항목 code */
	public record ItemWithRating(String itemId, String name, RatingValue rating) {
	}
}
