package com.birdnest.market.product.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.product.dto.ProductResponse;
import com.birdnest.market.product.service.ProductService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Service tests of {@link ProductServiceImpl}. */
class ProductServiceImplTest extends PostgresTestBase {

  private static final int PRODUCT_COUNT = 2;
  private static final long CLEANED_MIN_PRICE = 2600000L;
  private static final long RAW_MIN_PRICE = 1700000L;

  private final ProductService products;

  @Autowired
  ProductServiceImplTest(ProductService products) {
    this.products = products;
  }

  @Test
  void listReturnsSeedProductsSortedByCode() {
    List<ProductResponse> list = products.list();

    assertEquals(PRODUCT_COUNT, list.size());
    assertEquals("CLEANED_NEST", list.get(0).getCode());
    assertEquals(CLEANED_MIN_PRICE, list.get(0).getMinPricePer100g());
    assertEquals("RAW_NEST", list.get(1).getCode());
    assertEquals(RAW_MIN_PRICE, list.get(1).getMinPricePer100g());
  }
}
