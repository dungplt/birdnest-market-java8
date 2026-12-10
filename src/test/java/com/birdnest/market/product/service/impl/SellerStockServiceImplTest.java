package com.birdnest.market.product.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.common.QuantityUnit;
import com.birdnest.market.product.ProductTestSupport;
import com.birdnest.market.product.dto.StockRequest;
import com.birdnest.market.product.dto.StockResponse;
import com.birdnest.market.product.service.SellerStockService;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Service tests of {@link SellerStockServiceImpl}. */
class SellerStockServiceImplTest extends PostgresTestBase {

  private static final String RAW = "RAW_NEST";
  private static final long STOCK_GRAMS = 1050L;

  private final SellerStockService stocks;
  private final ProductTestSupport products;

  @Autowired
  SellerStockServiceImplTest(SellerStockService stocks, ProductTestSupport products) {
    this.stocks = stocks;
    this.products = products;
  }

  @Test
  void setStoresGramsAndReturnsText() {
    long sellerId = products.saveUser(true);

    StockResponse response = stocks.set(sellerId, RAW, request("1.05", QuantityUnit.KG));

    assertEquals(STOCK_GRAMS, response.getQuantity().getGrams());
    assertEquals("1 kg 50 g", response.getQuantity().getText());
    assertNotNull(response.getUpdatedAt());
  }

  @Test
  void setRejectsUserWithoutSellerFlag() {
    long userId = products.saveUser(false);

    BusinessException ex = assertThrows(BusinessException.class,
        () -> stocks.set(userId, RAW, request("1", QuantityUnit.KG)));

    assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
  }

  @Test
  void setUnknownProductIsNotFound() {
    long sellerId = products.saveUser(true);

    BusinessException ex = assertThrows(BusinessException.class,
        () -> stocks.set(sellerId, "NO_SUCH_NEST", request("1", QuantityUnit.KG)));

    assertEquals(ErrorCode.PRODUCT_NOT_FOUND, ex.getErrorCode());
  }

  @Test
  void listOwnOfNeverSellerIsEmpty() {
    long userId = products.saveUser(false);

    List<StockResponse> list = stocks.listOwn(userId);

    assertEquals(0, list.size());
  }

  private static StockRequest request(String amount, QuantityUnit unit) {
    StockRequest request = new StockRequest();
    request.setAmount(new BigDecimal(amount));
    request.setUnit(unit);
    return request;
  }
}
