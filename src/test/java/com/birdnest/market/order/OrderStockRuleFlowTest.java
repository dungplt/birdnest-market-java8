package com.birdnest.market.order;

import static com.birdnest.market.listing.ListingTestSupport.line;
import static com.birdnest.market.listing.ListingTestSupport.postBody;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.listing.ListingTestSupport;
import com.birdnest.market.product.entity.ProductCode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/**
 * The stock rule of CR-3 and CR-4 with an open order (CR-5). The grams of an open order count as
 * committed stock. Stock 1000 g. Post A holds 500 g, post B holds 300 g. A buyer orders 300 g
 * from post A, so the hold is 300 g. The committed grams are 800 g.
 */
class OrderStockRuleFlowTest extends PostgresTestBase {

  private static final String POST_A_GRAMS = "500";
  private static final String POST_B_GRAMS = "300";
  private static final String ORDER_GRAMS = "300";
  private static final String STOCK_FLOOR = "800";
  private static final String STOCK_BELOW_FLOOR = "750";
  private static final String RAISE_REFUSED_WITH_HOLD = "450";
  private static final String RAISE_REFUSED_AFTER_CANCEL = "550";
  private static final String RAISE_ALLOWED_AFTER_CANCEL = "500";
  private static final long RAW_PRICE = 1800000L;
  private static final String POST_TITLE = "Second post";
  private static final String GRAMS_UNIT = "G";
  private static final String LST_002 = "LST-002";
  private static final String LST_003 = "LST-003";
  private static final String JSON_CODE = "$.code";
  private static final long POST_A_WITH_HOLD = 200L;
  private static final long POST_A_AFTER_CANCEL = 500L;
  private static final long STOCK_UNCHANGED = 1000L;
  private static final long STOCK_AFTER_LOWER = 800L;

  private final OrderTestSupport support;
  private final ListingTestSupport listings;

  @Autowired
  OrderStockRuleFlowTest(OrderTestSupport support, ListingTestSupport listings) {
    this.support = support;
    this.listings = listings;
  }

  @Test
  void openOrderLimitsRaiseAndLowerUntilCancelGivesTheGramsBack() throws Exception {
    OrderTestSupport.Post postA = support.newPost(POST_A_GRAMS, null);
    String token = postA.sellerToken();
    listings.create(token, postBody(POST_TITLE,
            line(ProductCode.RAW_NEST.name(), RAW_PRICE, POST_B_GRAMS, GRAMS_UNIT)))
        .andExpect(status().isCreated());
    OrderTestSupport.Buyer buyer = support.newBuyer();
    final long orderId = support.placeLine(buyer, postA, ORDER_GRAMS);
    assertEquals(POST_A_WITH_HOLD, postGrams(postA));

    // Stock minus post B minus the hold is 400 g, so post A cannot go to 450 g.
    raise(token, postA, RAISE_REFUSED_WITH_HOLD)
        .andExpect(status().isConflict())
        .andExpect(jsonPath(JSON_CODE).value(LST_002));
    assertEquals(POST_A_WITH_HOLD, postGrams(postA));

    // The stock may not go below posts plus holds (800 g). 750 g is refused.
    setStock(token, STOCK_BELOW_FLOOR)
        .andExpect(status().isConflict())
        .andExpect(jsonPath(JSON_CODE).value(LST_003));
    assertEquals(STOCK_UNCHANGED, support.stockGrams(postA.sellerId(), ProductCode.RAW_NEST));

    support.cancelOrder(buyer.token(), orderId).andExpect(status().isOk());
    assertEquals(POST_A_AFTER_CANCEL, postGrams(postA));

    // After the cancel the hold is post grams, so the stock may go down to 800 g.
    setStock(token, STOCK_FLOOR).andExpect(status().isOk());
    assertEquals(STOCK_AFTER_LOWER, support.stockGrams(postA.sellerId(), ProductCode.RAW_NEST));

    // After the cancel post A may hold 500 g again. 550 g is still refused.
    raise(token, postA, RAISE_REFUSED_AFTER_CANCEL)
        .andExpect(status().isConflict())
        .andExpect(jsonPath(JSON_CODE).value(LST_002));
    raise(token, postA, RAISE_ALLOWED_AFTER_CANCEL).andExpect(status().isOk());
    assertEquals(POST_A_AFTER_CANCEL, postGrams(postA));
  }

  private long postGrams(OrderTestSupport.Post post) {
    return support.postGrams(post.listingId(), ProductCode.RAW_NEST);
  }

  private ResultActions raise(String token, OrderTestSupport.Post post, String grams)
      throws Exception {
    return listings.update(token, post.listingId(),
        postBody(POST_TITLE, line(ProductCode.RAW_NEST.name(), RAW_PRICE, grams, GRAMS_UNIT)));
  }

  private ResultActions setStock(String token, String grams) throws Exception {
    return listings.setStock(token, ProductCode.RAW_NEST.name(), grams, GRAMS_UNIT);
  }
}
