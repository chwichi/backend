package com.chwichi.backend.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "item")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Item {

	@Id
	private Long id;

	@Column(name = "category_id", nullable = false)
	private Long categoryId;

	/** 기본 항목 고유 ID. 클라이언트 API와 Python 요청의 itemId로 사용 */
	@Column(nullable = false, unique = true)
	private String code;

	@Column(nullable = false)
	private String name;

	@Column(name = "catalog_version", nullable = false)
	private String catalogVersion;

	@Column(nullable = false)
	private boolean active;
}
