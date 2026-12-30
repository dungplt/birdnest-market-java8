package com.birdnest.market.listing.controller;

import com.birdnest.market.listing.dto.PromotionRequest;
import com.birdnest.market.listing.dto.PromotionResponse;
import com.birdnest.market.listing.service.PromotionService;
import javax.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Admin tools for the promotion of a post. Access is limited to ADMIN by the security rules. */
@RestController
@RequestMapping("/api/admin/listings/{id}/promotion")
public class AdminPromotionController {

  private final PromotionService promotionService;

  /**
   * Creates the controller.
   *
   * @param promotionService the promotion logic
   */
  public AdminPromotionController(PromotionService promotionService) {
    this.promotionService = promotionService;
  }

  /**
   * Returns the promotion of a post.
   *
   * @param id the post ID in the path
   * @return the promotion that counts now
   */
  @GetMapping
  public PromotionResponse get(@PathVariable("id") Long id) {
    return promotionService.get(id);
  }

  /**
   * Replaces the promotion of a post.
   *
   * @param jwt the access token of the ADMIN
   * @param id the post ID in the path
   * @param request the priority, its end, and all special tags
   * @return the promotion after the change
   */
  @PutMapping
  public PromotionResponse update(@AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") Long id, @Valid @RequestBody PromotionRequest request) {
    return promotionService.update(Long.valueOf(jwt.getSubject()), id, request);
  }
}
