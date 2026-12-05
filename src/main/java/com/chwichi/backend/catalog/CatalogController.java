package com.chwichi.backend.catalog;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.chwichi.backend.catalog.CatalogService.ItemWithRating;
import com.chwichi.backend.member.CurrentMember;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CatalogController {

	private final CatalogService catalogService;
	private final CurrentMember currentMember;

	@GetMapping
	public List<CategorySummary> categories() {
		return catalogService.getCategories(currentMember.id());
	}

	@GetMapping("/{categoryId}/items")
	public List<ItemWithRating> items(@PathVariable long categoryId) {
		return catalogService.getItems(categoryId, currentMember.id());
	}
}
