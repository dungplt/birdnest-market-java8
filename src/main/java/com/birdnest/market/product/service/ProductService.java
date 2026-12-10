package com.birdnest.market.product.service;

import com.birdnest.market.product.dto.ProductResponse;
import java.util.List;

/** The nest products and their minimum prices. */
public interface ProductService {

  /**
   * Returns all products, sorted by code.
   *
   * @return the products
   */
  List<ProductResponse> list();
}
