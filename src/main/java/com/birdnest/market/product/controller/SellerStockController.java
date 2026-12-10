package com.birdnest.market.product.controller;

import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.product.dto.StockRequest;
import com.birdnest.market.product.dto.StockResponse;
import com.birdnest.market.product.service.SellerStockService;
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

/** Endpoints for a seller to read and set own stock. */
@RestController
@RequestMapping("/api/seller/stock")
@Validated
public class SellerStockController {

  private final SellerStockService sellerStockService;

  /**
   * Creates the controller.
   *
   * @param sellerStockService the stock logic
   */
  public SellerStockController(SellerStockService sellerStockService) {
    this.sellerStockService = sellerStockService;
  }

  /**
   * Lists the stock of the caller.
   *
   * @param jwt the access token of the caller
   * @return the rows, sorted by product code
   */
  @GetMapping
  public List<StockResponse> listOwn(@AuthenticationPrincipal Jwt jwt) {
    return sellerStockService.listOwn(Long.valueOf(jwt.getSubject()));
  }

  /**
   * Sets the stock of the caller for one product.
   *
   * @param jwt the access token of the caller
   * @param productCode the product code in the path
   * @param request the amount and unit
   * @return the row after the change
   */
  @PutMapping("/{productCode}")
  public StockResponse set(@AuthenticationPrincipal Jwt jwt,
      @PathVariable("productCode") @Size(max = ValidationLimits.KEY_MAX) String productCode,
      @Valid @RequestBody StockRequest request) {
    return sellerStockService.set(Long.valueOf(jwt.getSubject()), productCode, request);
  }
}
