package com.chwichi.backend.catalog;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ItemRepository extends JpaRepository<Item, Long> {

	List<Item> findByCategoryIdAndActiveTrueOrderById(Long categoryId);

	Optional<Item> findByCodeAndActiveTrue(String code);
}
