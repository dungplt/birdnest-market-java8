package com.birdnest.market.listing.service;

import com.birdnest.market.common.PageResponse;
import com.birdnest.market.listing.dto.PostRequest;
import com.birdnest.market.listing.dto.PostResponse;

/** The seller side of the posts: create, edit, switch on or off, and the own list. */
public interface SellerListingService {

  /**
   * Returns one page of the posts of a seller, on and off, newest first. A user who is not a
   * seller gets the posts that exist, which are none for a user who never sold.
   *
   * @param sellerId the seller ID
   * @param page the page index, or null for 0
   * @param size the page size, or null for the default
   * @return the page of posts
   */
  PageResponse<PostResponse> listOwn(Long sellerId, Integer page, Integer size);

  /**
   * Creates a post in the store of a seller. The post is switched on, and its grams must fit in
   * the free stock.
   *
   * @param sellerId the seller ID
   * @param request the title, description, lines, photos, and common tags
   * @return the post after the change
   */
  PostResponse create(Long sellerId, PostRequest request);

  /**
   * Replaces the title, description, and lines of an own post. A switched-on post must still fit
   * in the free stock. Without photos or tags in the request, the post keeps them. Special tags and
   * the priority never change here.
   *
   * @param sellerId the seller ID
   * @param listingId the post ID
   * @param request the new title, description, lines, photos, and common tags
   * @return the post after the change
   */
  PostResponse update(Long sellerId, Long listingId, PostRequest request);

  /**
   * Switches an own post on or off. Switching on must fit in the free stock.
   *
   * @param sellerId the seller ID
   * @param listingId the post ID
   * @param active the new state
   * @return the post after the change
   */
  PostResponse setActive(Long sellerId, Long listingId, boolean active);
}
