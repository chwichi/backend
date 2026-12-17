package com.chwichi.backend.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "category")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Category {

	@Id
	private Long id;

	/** 카테고리 고유 코드. Python 요청의 categoryId로 사용 (W02-1-1 4-1절 예시 C-ACT) */
	@Column(nullable = false, unique = true)
	private String code;

	@Column(nullable = false)
	private String name;

	/** 상위 묶음 코드: ACT(활동)·PLC(장소)·FOD(음식). 퀘스트·코인의 카테고리 단위 */
	@Column(name = "group_code", nullable = false)
	private String groupCode;

	@Column(name = "sort_order", nullable = false)
	private int sortOrder;

	@Column(name = "catalog_version", nullable = false)
	private String catalogVersion;
}
