package com.birdnest.market.product.service.impl;

import com.birdnest.market.product.dto.ProductResponse;
import com.birdnest.market.product.repository.ProductRepository;
import com.birdnest.market.product.service.ProductService;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

/** The nest products and their minimum prices. */
@Service
public class ProductServiceImpl implements ProductService {

  private final ProductRepository products;

  /**
   * Creates the service.
   *
   * @param products data access for products
   */
  public ProductServiceImpl(ProductRepository products) {
    this.products = products;
  }

  /**
   * Returns all products, sorted by code.
   *
   * @return the products
   */
  @Override
  public List<ProductResponse> list() {
    return products.findAll(Sort.by(Sort.Direction.ASC, "code")).stream()
        .map(ProductResponse::from)
        .collect(Collectors.toList());
  }
}
