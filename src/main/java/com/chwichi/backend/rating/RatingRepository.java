package com.chwichi.backend.rating;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RatingRepository extends JpaRepository<Rating, RatingId> {

	List<Rating> findByIdMemberIdAndIdItemIdIn(Long memberId, Collection<Long> itemIds);

	/** AI 입력용: 평가값이 있는 활성 항목만. 메모는 조회하지 않음 */
	@Query("""
			select new com.chwichi.backend.rating.RatedItem(
			    i.code, i.name, c.code, c.name, r.rating, i.catalogVersion)
			from Rating r
			join Item i on i.id = r.id.itemId
			join Category c on c.id = i.categoryId
			where r.id.memberId = :memberId and r.rating is not null and i.active = true
			order by c.sortOrder, i.id
			""")
	List<RatedItem> findRatedItems(@Param("memberId") long memberId);

	/**
	 * 같은 (회원, 항목) 행을 갱신. 동시에 처음 저장해도 기본키 충돌이 나지 않도록 upsert 사용.
	 * rated_at은 평가값이 새 값으로 바뀔 때만 갱신함(같은 값 재저장·해제·메모 수정은 그대로). 퀘스트 완료 판정용
	 */
	@Modifying
	@Query(value = """
			insert into rating (member_id, item_id, rating, rated_at, updated_at)
			values (:memberId, :itemId, cast(:rating as varchar),
			        case when cast(:rating as varchar) is null then null else now() end, now())
			on conflict (member_id, item_id)
			do update set
			    rating = excluded.rating,
			    rated_at = case
			        when excluded.rating is not null and excluded.rating is distinct from rating.rating then now()
			        else rating.rated_at
			    end,
			    updated_at = now()
			""", nativeQuery = true)
	void upsertRating(@Param("memberId") long memberId, @Param("itemId") long itemId,
			@Param("rating") String rating);
}
