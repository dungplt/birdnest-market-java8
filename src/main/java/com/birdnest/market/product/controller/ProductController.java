package com.birdnest.market.product.controller;

import com.birdnest.market.product.dto.ProductResponse;
import com.birdnest.market.product.service.ProductService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Endpoint for any logged-in user to list the products. */
@RestController
@RequestMapping("/api/products")
public class ProductController {

  private final ProductService productService;

  /**
   * Creates the controller.
   *
   * @param productService the product logic
   */
  public ProductController(ProductService productService) {
    this.productService = productService;
  }

  /**
   * Lists the products.
   *
   * @return the products, sorted by code
   */
  @GetMapping
  public List<ProductResponse> list() {
    return productService.list();
  }
}
