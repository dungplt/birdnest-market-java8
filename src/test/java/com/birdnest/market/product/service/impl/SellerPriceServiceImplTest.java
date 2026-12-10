package com.birdnest.market.product.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.product.ProductTestSupport;
import com.birdnest.market.product.dto.PriceRequest;
import com.birdnest.market.product.dto.PriceResponse;
import com.birdnest.market.product.service.SellerPriceService;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Service tests of {@link SellerPriceServiceImpl}. */
class SellerPriceServiceImplTest extends PostgresTestBase {

  private static final String RAW = "RAW_NEST";
  private static final long PRICE = 1800000L;

  private final SellerPriceService prices;
  private final ProductTestSupport products;

  @Autowired
  SellerPriceServiceImplTest(SellerPriceService prices, ProductTestSupport products) {
    this.prices = prices;
    this.products = products;
  }

  @Test
  void setStoresPrice() {
    long sellerId = products.saveUser(true);

    PriceResponse response = prices.set(sellerId, RAW, request("1800000"));

    assertEquals(PRICE, response.getPricePer100g());
    assertNotNull(response.getUpdatedAt());
  }

  @Test
  void setBelowMinimumIsRejected() {
    long sellerId = products.saveUser(true);

    BusinessException ex = assertThrows(BusinessException.class,
        () -> prices.set(sellerId, RAW, request("1699999")));

    assertEquals(ErrorCode.PRICE_BELOW_MINIMUM, ex.getErrorCode());
  }

  @Test
  void setRejectsUserWithoutSellerFlag() {
    long userId = products.saveUser(false);

    BusinessException ex = assertThrows(BusinessException.class,
        () -> prices.set(userId, RAW, request("1800000")));

    assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
  }

  private static PriceRequest request(String value) {
    PriceRequest request = new PriceRequest();
    request.setPricePer100g(new BigDecimal(value));
    return request;
  }
}
