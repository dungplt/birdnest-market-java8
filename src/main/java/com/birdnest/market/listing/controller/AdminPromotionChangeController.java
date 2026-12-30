package com.birdnest.market.listing.controller;

import com.birdnest.market.common.PageResponse;
import com.birdnest.market.listing.dto.PromotionChangeResponse;
import com.birdnest.market.listing.service.PromotionChangeService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Records of the tag and promotion changes. Access is limited to ADMIN by the security rules. */
@RestController
@RequestMapping("/api/admin/promotion-changes")
public class AdminPromotionChangeController {

  private final PromotionChangeService changeService;

  /**
   * Creates the controller.
   *
   * @param changeService the record logic
   */
  public AdminPromotionChangeController(PromotionChangeService changeService) {
    this.changeService = changeService;
  }

  /**
   * Lists the records, newest first.
   *
   * @param listingId the post to keep, or none
   * @param tagCode the tag to keep, or none
   * @param page the page index, from 0
   * @param size the page size
   * @return the page of records
   */
  @GetMapping
  public PageResponse<PromotionChangeResponse> list(
      @RequestParam(value = "listingId", required = false) Long listingId,
      @RequestParam(value = "tagCode", required = false) String tagCode,
      @RequestParam(value = "page", required = false) Integer page,
      @RequestParam(value = "size", required = false) Integer size) {
    return changeService.list(listingId, tagCode, page, size);
  }
}
