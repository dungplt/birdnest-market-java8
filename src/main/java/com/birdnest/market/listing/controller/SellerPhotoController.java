package com.birdnest.market.listing.controller;

import com.birdnest.market.listing.dto.PhotoUploadResponse;
import com.birdnest.market.listing.service.PhotoService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Endpoint for a seller to get an upload ticket for a photo. */
@RestController
@RequestMapping("/api/seller/photo-uploads")
public class SellerPhotoController {

  private final PhotoService photoService;

  /**
   * Creates the controller.
   *
   * @param photoService the photo logic
   */
  public SellerPhotoController(PhotoService photoService) {
    this.photoService = photoService;
  }

  /**
   * Makes a ticket for the upload of one photo.
   *
   * @param jwt the access token of the caller
   * @return the ticket
   */
  @PostMapping
  public PhotoUploadResponse newUpload(@AuthenticationPrincipal Jwt jwt) {
    return photoService.newUpload(Long.valueOf(jwt.getSubject()));
  }
}
