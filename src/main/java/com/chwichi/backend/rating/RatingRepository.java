package com.chwichi.backend.rating;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RatingRepository extends JpaRepository<Rating, RatingId> {

	List<Rating> findByIdMemberIdAndIdItemIdIn(Long memberId, Collection<Long> itemIds);

	/** 같은 (회원, 항목) 행을 갱신. 동시에 처음 저장해도 기본키 충돌이 나지 않도록 upsert 사용 */
	@Modifying
	@Query(value = """
			insert into rating (member_id, item_id, rating, updated_at)
			values (:memberId, :itemId, :rating, now())
			on conflict (member_id, item_id)
			do update set rating = excluded.rating, updated_at = now()
			""", nativeQuery = true)
	void upsertRating(@Param("memberId") long memberId, @Param("itemId") long itemId,
			@Param("rating") String rating);
}
