package com.birdnest.market.listing.service;

import com.birdnest.market.common.PageResponse;
import com.birdnest.market.listing.dto.PromotionChangeResponse;

/** Reads the records of the tag and promotion changes. Only an ADMIN calls it. */
public interface PromotionChangeService {

  /**
   * Returns one page of the records, newest first.
   *
   * @param listingId the post to keep, or null for no condition
   * @param tagCode the tag to keep, or null for no condition
   * @param page the page index, or null for 0
   * @param size the page size, or null for the default
   * @return the page of records
   * @throws com.birdnest.market.common.BusinessException COM-001 when the page or size is not
   *     valid, or TAG-001 when the tag code is unknown
   */
  PageResponse<PromotionChangeResponse> list(Long listingId, String tagCode, Integer page,
      Integer size);
}
