package com.birdnest.market.product.controller;

import com.birdnest.market.product.dto.StockResponse;
import com.birdnest.market.product.service.SellerStockService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Admin read of the stock of any seller. Access is limited to ADMIN by the security rules. */
@RestController
@RequestMapping("/api/admin/sellers")
public class AdminSellerStockController {

  private final SellerStockService sellerStockService;

  /**
   * Creates the controller.
   *
   * @param sellerStockService the stock logic
   */
  public AdminSellerStockController(SellerStockService sellerStockService) {
    this.sellerStockService = sellerStockService;
  }

  /**
   * Lists the stock of one seller.
   *
   * @param userId the user ID
   * @return the rows, sorted by product code
   */
  @GetMapping("/{userId}/stock")
  public List<StockResponse> listStock(@PathVariable("userId") Long userId) {
    return sellerStockService.listOfSeller(userId);
  }
}
