package com.birdnest.market.listing.service;

import com.birdnest.market.common.PageResponse;
import com.birdnest.market.listing.dto.PostFilter;
import com.birdnest.market.listing.dto.PostResponse;
import com.birdnest.market.listing.dto.PostSort;
import com.birdnest.market.listing.dto.StoreResponse;
import com.birdnest.market.listing.dto.SummaryResponse;

/** The public side of the posts: the list, one post, and a seller's store. No login needed. */
public interface PublicListingService {

  /**
   * Returns one page of the public posts that match the search and the filters.
   *
   * @param filter the search text, the filters, and the sort
   * @param page the page index, or null for 0
   * @param size the page size, or null for the default
   * @return the page of summaries
   * @throws com.birdnest.market.common.BusinessException COM-001 when the page or size is not
   *     valid, PRD-001 when the product code is unknown, LOC-001 when a province code is
   *     unknown, or TAG-001 when a tag code is unknown
   */
  PageResponse<SummaryResponse> list(PostFilter filter, Integer page, Integer size);

  /**
   * Returns one post. A post that is switched off is returned too, with {@code active} false:
   * product information must stay available after the sale ends.
   *
   * @param listingId the post ID
   * @return the post
   * @throws com.birdnest.market.common.BusinessException LST-001 when no post has this
   *     ID, or its seller is locked or cannot sell
   */
  PostResponse detail(Long listingId);

  /**
   * Returns the store of a seller: the seller block and one page of its public posts.
   *
   * @param sellerId the seller ID
   * @param productCode the product type to keep, or null for all types
   * @param sort the order, or null for newest first. PRIORITY is refused
   * @param page the page index, or null for 0
   * @param size the page size, or null for the default
   * @return the store
   * @throws com.birdnest.market.common.BusinessException COM-001 when the page or size is not
   *     valid or the sort is PRIORITY, PRD-001 when the product code is unknown, or LST-005 when
   *     the seller is not a public seller
   */
  StoreResponse store(Long sellerId, String productCode, PostSort sort, Integer page,
      Integer size);
}
