package com.birdnest.market.product.service.impl;

import static com.birdnest.market.listing.ListingTestSupport.lineOf;
import static com.birdnest.market.listing.ListingTestSupport.postRequest;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.common.QuantityUnit;
import com.birdnest.market.listing.ListingTestSupport;
import com.birdnest.market.listing.service.SellerListingService;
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
  private static final long STOCK_BEFORE_GRAMS = 1000L;
  private static final String POST_PRICE = "1800000";
  private static final String POST_GRAMS = "500";
  private static final String LOWER_GRAMS = "450";

  private final SellerStockService stocks;
  private final ProductTestSupport products;
  private final ListingTestSupport listings;
  private final SellerListingService posts;

  @Autowired
  SellerStockServiceImplTest(SellerStockService stocks, ProductTestSupport products,
      ListingTestSupport listings, SellerListingService posts) {
    this.stocks = stocks;
    this.products = products;
    this.listings = listings;
    this.posts = posts;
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
  void setRejectsStockBelowSwitchedOnPostsAndKeepsOldStock() {
    long sellerId = listings.directSeller();
    stocks.set(sellerId, RAW, request("1", QuantityUnit.KG));
    posts.create(sellerId, postRequest("On",
        lineOf(RAW, POST_PRICE, POST_GRAMS, QuantityUnit.G)));

    BusinessException ex = assertThrows(BusinessException.class,
        () -> stocks.set(sellerId, RAW, request(LOWER_GRAMS, QuantityUnit.G)));

    assertEquals(ErrorCode.STOCK_BELOW_LISTINGS, ex.getErrorCode());
    List<StockResponse> rows = stocks.listOwn(sellerId);
    assertEquals(STOCK_BEFORE_GRAMS, rows.get(0).getQuantity().getGrams());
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
