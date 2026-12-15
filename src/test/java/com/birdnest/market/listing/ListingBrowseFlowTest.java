package com.birdnest.market.listing;

import static com.birdnest.market.listing.ListingTestSupport.line;
import static com.birdnest.market.listing.ListingTestSupport.postBody;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.MutableClock;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.product.ProductTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Flow 2: a visitor without a token browses the posts, opens one post, and opens the store of
 * its seller.
 */
class ListingBrowseFlowTest extends PostgresTestBase {

  private static final String RAW = "RAW_NEST";
  private static final long RAW_PRICE = 1800000L;
  private static final String HALF_KG = "500";
  private static final String THOUSAND = "1000";
  private static final String ALL_ON_ONE_PAGE = "100";
  private static final String LIST_PATH = "/api/listings";
  private static final String DETAIL_PATH = "/api/listings/{id}";
  private static final String STORE_PATH = "/api/stores/{sellerId}";
  private static final String TITLE = "Browse post";
  private static final String SHOP_NAME = "Nest Shop";
  private static final String PROVINCE_HANOI = "01";

  private final MockMvc mockMvc;
  private final ListingTestSupport listings;
  private final ProductTestSupport products;
  private final MutableClock clock;

  @Autowired
  ListingBrowseFlowTest(MockMvc mockMvc, ListingTestSupport listings,
      ProductTestSupport products, MutableClock clock) {
    this.mockMvc = mockMvc;
    this.listings = listings;
    this.products = products;
    this.clock = clock;
  }

  @BeforeEach
  void useRealClock() {
    // Other tests may leave a fixed clock. The post must be the newest one.
    clock.reset();
  }

  @Test
  void visitorBrowsesListPostAndStore() throws Exception {
    String token = listings.sellerWithLocation();
    listings.setStock(token, RAW, THOUSAND, "G").andExpect(status().isOk());
    long sellerId = products.userId(token);
    long postId = listings.idOf(listings.create(token,
        postBody(TITLE, line(RAW, RAW_PRICE, HALF_KG, "G"))));

    // 1. The visitor lists the posts without a token: 200, and the post is in the list.
    String itemPath = "$.items[?(@.id == " + postId + ")]";
    mockMvc.perform(get(LIST_PATH).param("size", ALL_ON_ONE_PAGE))
        .andExpect(status().isOk())
        .andExpect(jsonPath(itemPath, hasSize(1)))
        .andExpect(jsonPath(itemPath + ".outOfStock").value(false));

    // 2. The visitor opens the post: 200, with its line and no images.
    mockMvc.perform(get(DETAIL_PATH, postId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.title").value(TITLE))
        .andExpect(jsonPath("$.lines[0].productCode").value(RAW))
        .andExpect(jsonPath("$.lines[0].pricePer100g").value(RAW_PRICE))
        .andExpect(jsonPath("$.images", hasSize(0)))
        .andExpect(jsonPath("$.seller.id").value(sellerId));

    // 3. The visitor opens the store with the type filter: 200, the store, and the post.
    mockMvc.perform(get(STORE_PATH, sellerId).param("productCode", RAW))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.seller.name").value(SHOP_NAME))
        .andExpect(jsonPath("$.seller.province.code").value(PROVINCE_HANOI))
        .andExpect(jsonPath("$.seller.listingCount").value(1))
        .andExpect(jsonPath("$.listings.items", hasSize(1)))
        .andExpect(jsonPath("$.listings.items[0].id").value(postId));
  }
}
