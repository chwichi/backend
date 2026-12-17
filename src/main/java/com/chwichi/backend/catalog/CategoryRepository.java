package com.chwichi.backend.catalog;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CategoryRepository extends JpaRepository<Category, Long> {

	@Query("""
			select new com.chwichi.backend.catalog.CategorySummary(
			    c.id, c.code, c.groupCode, c.name, count(distinct i.id), count(r.rating))
			from Category c
			left join Item i on i.categoryId = c.id and i.active = true
			left join Rating r on r.id.itemId = i.id and r.id.memberId = :memberId
			group by c.id, c.code, c.groupCode, c.name, c.sortOrder
			order by c.sortOrder
			""")
	List<CategorySummary> findSummaries(@Param("memberId") long memberId);
}
