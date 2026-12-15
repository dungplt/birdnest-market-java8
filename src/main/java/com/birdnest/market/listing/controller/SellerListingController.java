package com.birdnest.market.listing.controller;

import com.birdnest.market.common.PageResponse;
import com.birdnest.market.listing.dto.ActiveRequest;
import com.birdnest.market.listing.dto.PostRequest;
import com.birdnest.market.listing.dto.PostResponse;
import com.birdnest.market.listing.service.SellerListingService;
import javax.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints for a seller to read, create, edit, and switch own posts. */
@RestController
@RequestMapping("/api/seller/listings")
@Validated
public class SellerListingController {

  private final SellerListingService sellerListingService;

  /**
   * Creates the controller.
   *
   * @param sellerListingService the post logic of the seller
   */
  public SellerListingController(SellerListingService sellerListingService) {
    this.sellerListingService = sellerListingService;
  }

  /**
   * Lists the posts of the caller, on and off.
   *
   * @param jwt the access token of the caller
   * @param page the page index, from 0
   * @param size the page size
   * @return the page of posts
   */
  @GetMapping
  public PageResponse<PostResponse> listOwn(@AuthenticationPrincipal Jwt jwt,
      @RequestParam(value = "page", required = false) Integer page,
      @RequestParam(value = "size", required = false) Integer size) {
    return sellerListingService.listOwn(Long.valueOf(jwt.getSubject()), page, size);
  }

  /**
   * Creates a post of the caller.
   *
   * @param jwt the access token of the caller
   * @param request the title, description, and lines
   * @return the new post
   */
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public PostResponse create(@AuthenticationPrincipal Jwt jwt,
      @Valid @RequestBody PostRequest request) {
    return sellerListingService.create(Long.valueOf(jwt.getSubject()), request);
  }

  /**
   * Replaces a post of the caller.
   *
   * @param jwt the access token of the caller
   * @param id the post ID in the path
   * @param request the new title, description, and lines
   * @return the post after the change
   */
  @PutMapping("/{id}")
  public PostResponse update(@AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") Long id, @Valid @RequestBody PostRequest request) {
    return sellerListingService.update(Long.valueOf(jwt.getSubject()), id, request);
  }

  /**
   * Switches a post of the caller on or off.
   *
   * @param jwt the access token of the caller
   * @param id the post ID in the path
   * @param request the new state
   * @return the post after the change
   */
  @PutMapping("/{id}/active")
  public PostResponse setActive(@AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") Long id, @Valid @RequestBody ActiveRequest request) {
    return sellerListingService.setActive(Long.valueOf(jwt.getSubject()), id,
        request.getActive());
  }
}
