package com.birdnest.market.listing.controller;

import com.birdnest.market.common.PageResponse;
import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.listing.dto.PostFilter;
import com.birdnest.market.listing.dto.PostResponse;
import com.birdnest.market.listing.dto.PostSort;
import com.birdnest.market.listing.dto.StoreResponse;
import com.birdnest.market.listing.dto.SummaryResponse;
import com.birdnest.market.listing.service.PublicListingService;
import java.util.List;
import javax.validation.constraints.Size;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Public endpoints to browse the posts and the stores. No login is needed. */
@RestController
@Validated
public class PublicListingController {

  private final PublicListingService publicListingService;

  /**
   * Creates the controller.
   *
   * @param publicListingService the public post logic
   */
  public PublicListingController(PublicListingService publicListingService) {
    this.publicListingService = publicListingService;
  }

  /**
   * Lists the public posts. Without a sort, the newest post is first. With two or more tags, the
   * number of these tags on a post comes first, and without a sort then the title.
   *
   * @param query the search text, or none
   * @param productCode the product type to keep, or none for all types
   * @param provinceCodes the seller provinces to keep, or none for all
   * @param tagCodes the tags to keep, or none for all posts
   * @param sort the order, or none for the default
   * @param page the page index, from 0
   * @param size the page size
   * @return the page of summaries
   */
  @GetMapping("/api/listings")
  public PageResponse<SummaryResponse> list(
      @RequestParam(value = "q", required = false)
          @Size(max = ValidationLimits.SEARCH_MAX) String query,
      @RequestParam(value = "productCode", required = false)
          @Size(max = ValidationLimits.KEY_MAX) String productCode,
      @RequestParam(value = "provinceCode", required = false) List<String> provinceCodes,
      @RequestParam(value = "tagCode", required = false) List<String> tagCodes,
      @RequestParam(value = "sort", required = false) PostSort sort,
      @RequestParam(value = "page", required = false) Integer page,
      @RequestParam(value = "size", required = false) Integer size) {
    return publicListingService.list(
        new PostFilter(query, productCode, provinceCodes, sort, tagCodes), page, size);
  }

  /**
   * Returns one post, also when it is switched off ({@code active} is false then).
   *
   * @param id the post ID in the path
   * @return the post
   */
  @GetMapping("/api/listings/{id}")
  public PostResponse detail(@PathVariable("id") Long id) {
    return publicListingService.detail(id);
  }

  /**
   * Returns the store of a seller and its public posts.
   *
   * @param sellerId the seller ID in the path
   * @param productCode the product type to keep, or none for all types
   * @param sort the order, or none for newest first
   * @param page the page index, from 0
   * @param size the page size
   * @return the store
   */
  @GetMapping("/api/stores/{sellerId}")
  public StoreResponse store(@PathVariable("sellerId") Long sellerId,
      @RequestParam(value = "productCode", required = false)
          @Size(max = ValidationLimits.KEY_MAX) String productCode,
      @RequestParam(value = "sort", required = false) PostSort sort,
      @RequestParam(value = "page", required = false) Integer page,
      @RequestParam(value = "size", required = false) Integer size) {
    return publicListingService.store(sellerId, productCode, sort, page, size);
  }
}
