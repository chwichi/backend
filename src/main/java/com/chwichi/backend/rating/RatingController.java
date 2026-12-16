package com.chwichi.backend.rating;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.chwichi.backend.member.CurrentMember;
import com.fasterxml.jackson.annotation.JsonProperty;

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

	/** 메모 저장(입력칸을 벗어날 때). 본문 {"memo":"..."|null}. 비어 있으면 메모 삭제. 응답은 저장된 메모 */
	@PutMapping("/{itemId}/memo")
	public MemoResponse saveMemo(@PathVariable String itemId, @RequestBody MemoRequest request) {
		String memo = ratingService.saveMemo(currentMember.id(), itemId, request.memo());
		return new MemoResponse(itemId, memo);
	}

	/** 키가 없는 본문({})은 400. 값을 지우려면 {"rating":null}처럼 null을 직접 보내야 함 */
	public record RatingRequest(@JsonProperty(value = "rating", required = true) RatingValue rating) {
	}

	public record RatingResponse(String itemId, RatingValue rating) {
	}

	/** 키가 없는 본문({}, 오타)은 400. 메모를 지우려면 {"memo":null}처럼 null을 직접 보내야 함 */
	public record MemoRequest(@JsonProperty(value = "memo", required = true) String memo) {
	}

	public record MemoResponse(String itemId, String memo) {
	}
}
