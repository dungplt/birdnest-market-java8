package com.birdnest.market.listing.repository;

import com.birdnest.market.listing.entity.PromotionChange;
import org.springframework.data.jpa.repository.JpaRepository;

/** Data access for the records of the tag and promotion changes. */
public interface PromotionChangeRepository extends JpaRepository<PromotionChange, Long> {
}
