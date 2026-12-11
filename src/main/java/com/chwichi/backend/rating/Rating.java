package com.chwichi.backend.rating;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 현재 평가만 저장 (변경 이력 없음, W02-1-1). 쓰기는 RatingRepository.upsertRating 사용 */
@Entity
@Table(name = "rating")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Rating {

	@EmbeddedId
	private RatingId id;

	@Enumerated(EnumType.STRING)
	@Column(name = "rating")
	private RatingValue rating;

	@Column(name = "memo")
	private String memo;

	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;
}
