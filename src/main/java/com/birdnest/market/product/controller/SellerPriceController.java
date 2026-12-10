package com.birdnest.market.product.controller;

import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.product.dto.PriceRequest;
import com.birdnest.market.product.dto.PriceResponse;
import com.birdnest.market.product.service.SellerPriceService;
import java.util.List;
import javax.validation.Valid;
import javax.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints for a seller to read and set own price per 100 g. */
@RestController
@RequestMapping("/api/seller/prices")
@Validated
public class SellerPriceController {

  private final SellerPriceService sellerPriceService;

  /**
   * Creates the controller.
   *
   * @param sellerPriceService the price logic
   */
  public SellerPriceController(SellerPriceService sellerPriceService) {
    this.sellerPriceService = sellerPriceService;
  }

  /**
   * Lists the prices of the caller.
   *
   * @param jwt the access token of the caller
   * @return the rows, sorted by product code
   */
  @GetMapping
  public List<PriceResponse> listOwn(@AuthenticationPrincipal Jwt jwt) {
    return sellerPriceService.listOwn(Long.valueOf(jwt.getSubject()));
  }

  /**
   * Sets the price of the caller for one product.
   *
   * @param jwt the access token of the caller
   * @param productCode the product code in the path
   * @param request the new price
   * @return the row after the change
   */
  @PutMapping("/{productCode}")
  public PriceResponse set(@AuthenticationPrincipal Jwt jwt,
      @PathVariable("productCode") @Size(max = ValidationLimits.KEY_MAX) String productCode,
      @Valid @RequestBody PriceRequest request) {
    return sellerPriceService.set(Long.valueOf(jwt.getSubject()), productCode, request);
  }
}
