package com.birdnest.market.listing;

import static com.birdnest.market.listing.ListingTestSupport.line;
import static com.birdnest.market.listing.ListingTestSupport.postBody;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.product.ProductTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Flow 1: a seller sets the location, then creates a post. A post above the free stock is
 * refused.
 */
class ListingCreateFlowTest extends PostgresTestBase {

  private static final String RAW = "RAW_NEST";
  private static final long RAW_PRICE = 1800000L;

  private final ListingTestSupport listings;
  private final ProductTestSupport products;

  @Autowired
  ListingCreateFlowTest(ListingTestSupport listings, ProductTestSupport products) {
    this.listings = listings;
    this.products = products;
  }

  @Test
  void sellerSetsLocationAndCreatesPost() throws Exception {
    String token = products.newSellerToken();

    // 1. Without a location the post is refused: 409 LST-004.
    listings.create(token, postBody("Flow post", line(RAW, RAW_PRICE, "1000", "G")))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("LST-004"));

    // 2. The seller sets the location: 200, with the commune of Ba Dinh.
    listings.setLocation(token)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.commune.code").value("00004"));

    // 3. The seller sets the stock to 1 kg: 200.
    listings.setStock(token, RAW, "1", "KG").andExpect(status().isOk());

    // 4. The seller creates a post of 1 kg: 201, switched on.
    ResultActions created = listings.create(token,
        postBody("Flow post", line(RAW, RAW_PRICE, "1000", "G")));
    created.andExpect(status().isCreated())
        .andExpect(jsonPath("$.active").value(true));
    long id = listings.idOf(created);

    // 5. A second post needs stock that is not free: 409 LST-002.
    listings.create(token, postBody("Too much", line(RAW, RAW_PRICE, "50", "G")))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("LST-002"));

    // 6. The own list shows the one post, switched on.
    listings.listOwn(token)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items", hasSize(1)))
        .andExpect(jsonPath("$.items[0].id").value(id))
        .andExpect(jsonPath("$.items[0].active").value(true));
  }
}
