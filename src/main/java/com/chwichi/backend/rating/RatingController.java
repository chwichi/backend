package com.chwichi.backend.rating;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.chwichi.backend.member.CurrentMember;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/ratings")
@RequiredArgsConstructor
public class RatingController {

	private final RatingService ratingService;
	private final CurrentMember currentMember;

	/** 평가 저장(즉시). 본문 {"rating":"HIGH"|"MID"|"LOW"|null} */
	@PutMapping("/{itemId}")
	public RatingResponse save(@PathVariable String itemId, @RequestBody RatingRequest request) {
		ratingService.saveRating(currentMember.id(), itemId, request.rating());
		return new RatingResponse(itemId, request.rating());
	}

	public record RatingRequest(RatingValue rating) {
	}

	public record RatingResponse(String itemId, RatingValue rating) {
	}
}
