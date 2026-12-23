package com.birdnest.market.listing;

import static com.birdnest.market.listing.ListingTestSupport.line;
import static com.birdnest.market.listing.ListingTestSupport.postBody;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.listing.entity.Listing;
import com.birdnest.market.listing.repository.ListingRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Flow 3: a seller tries to lower the stock below a switched-on post, switches the post off,
 * lowers the stock, and then cannot switch the post on again.
 */
class ListingStockFlowTest extends PostgresTestBase {

  private static final String STOCK_PATH = "/api/seller/stock";
  private static final String CLEANED = "CLEANED_NEST";
  private static final long CLEANED_PRICE = 2600000L;
  private static final long STOCK_BEFORE = 1000L;
  private static final long STOCK_AFTER = 500L;

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final ListingTestSupport listings;
  private final ListingRepository repository;

  @Autowired
  ListingStockFlowTest(MockMvc mockMvc, ApiTestSupport support, ListingTestSupport listings,
      ListingRepository repository) {
    this.mockMvc = mockMvc;
    this.support = support;
    this.listings = listings;
    this.repository = repository;
  }

  @Test
  void sellerSwitchesPostAndLowersStock() throws Exception {
    String token = listings.sellerWithLocation();
    listings.setStock(token, CLEANED, "1", "KG").andExpect(status().isOk());
    ResultActions created = listings.create(token,
        postBody("Cleaned", line(CLEANED, CLEANED_PRICE, "1000", "G")));
    created.andExpect(status().isCreated());
    long id = listings.idOf(created);

    // 1. The stock goes below the switched-on post: 409 LST-003, and the stock is unchanged.
    listings.setStock(token, CLEANED, "500", "G")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("LST-003"));
    stockGrams(token, CLEANED, STOCK_BEFORE);

    // 2. The seller switches the post off: 200, and the post is off in the database.
    listings.setActive(token, id, false)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.active").value(false));
    assertFalse(isActive(id));

    // 3. The stock goes down to 500 g: 200, because the off post holds no stock.
    listings.setStock(token, CLEANED, "500", "G")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.quantity.grams").value(STOCK_AFTER));
    stockGrams(token, CLEANED, STOCK_AFTER);

    // 4. The seller switches the post on: 409 LST-002, and the post stays off.
    listings.setActive(token, id, true)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("LST-002"));
    assertFalse(isActive(id));
  }

  /** The seller has one stock row in this flow, so the first row is the row of the product. */
  private void stockGrams(String token, String productCode, long grams) throws Exception {
    mockMvc.perform(get(STOCK_PATH)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].productCode").value(productCode))
        .andExpect(jsonPath("$[0].quantity.grams").value(grams));
  }

  private boolean isActive(long id) {
    Listing post = repository.findById(id).orElseThrow(IllegalStateException::new);
    return post.isActive();
  }
}
