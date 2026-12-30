package com.birdnest.market.listing.service;

import com.birdnest.market.listing.dto.PromotionRequest;
import com.birdnest.market.listing.dto.PromotionResponse;

/** The promotion of a post: its priority and its special tags. Only an ADMIN calls it. */
public interface PromotionService {

  /**
   * Returns the promotion of a post that counts now.
   *
   * @param listingId the post ID
   * @return the promotion
   * @throws com.birdnest.market.common.BusinessException LST-001 when no post has this ID
   */
  PromotionResponse get(Long listingId);

  /**
   * Replaces the priority, its end, and all special tags of a post. Common tags stay.
   *
   * @param adminId the ADMIN, for the record of the change
   * @param listingId the post ID
   * @param request the new promotion
   * @return the promotion after the change
   * @throws com.birdnest.market.common.BusinessException COM-001 when an end date or a tag item
   *     is not valid, LST-001 when no post has this ID, TAG-001 when a tag code is unknown, or
   *     TAG-004 when a tag is not special
   */
  PromotionResponse update(Long adminId, Long listingId, PromotionRequest request);
}
