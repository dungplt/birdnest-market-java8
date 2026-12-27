package com.birdnest.market.listing;

import static com.birdnest.market.listing.ListingTestSupport.line;
import static com.birdnest.market.listing.ListingTestSupport.postBody;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.MutableClock;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.product.ProductTestSupport;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Flows of a visitor who searches, filters, and sorts the posts. */
class ListingSearchFlowTest extends PostgresTestBase {

  private static final String RAW = "RAW_NEST";
  private static final String CLEANED = "CLEANED_NEST";
  private static final long RAW_PRICE = 1800000L;
  private static final long RAW_PRICE_HIGH = 1900000L;
  private static final long CLEANED_PRICE = 2700000L;
  private static final String HUNDRED = "100";
  private static final String THOUSAND = "1000";
  private static final String LIST_PATH = "/api/listings";
  private static final String STORE_PATH = "/api/stores/{sellerId}";
  private static final String PROVINCE_HANOI = "01";
  private static final String PROVINCE_KHANH_HOA = "56";
  private static final String TOTAL = "$.totalElements";
  private static final String IDS = "$.items[*].id";
  private static final String STORE_IDS = "$.listings.items[*].id";
  private static final int TWO_POSTS = 2;
  private static final int THREE_POSTS = 3;

  private final MockMvc mockMvc;
  private final ListingTestSupport listings;
  private final ProductTestSupport products;
  private final MutableClock clock;

  @Autowired
  ListingSearchFlowTest(MockMvc mockMvc, ListingTestSupport listings,
      ProductTestSupport products, MutableClock clock) {
    this.mockMvc = mockMvc;
    this.listings = listings;
    this.products = products;
    this.clock = clock;
  }

  @BeforeEach
  void useRealClock() {
    clock.reset();
  }

  @Test
  void visitorSearchesFiltersSortsAndPages() throws Exception {
    String word = "w" + UUID.randomUUID().toString().replace("-", "");
    String token = stockedSeller();
    final int high = create(token, "Tổ yến " + word, line(RAW, RAW_PRICE_HIGH, HUNDRED, "G"));
    final int low = create(token, "Tổ yến " + word, line(RAW, RAW_PRICE, HUNDRED, "G"));
    final int cleaned =
        create(token, "Tổ yến " + word, line(CLEANED, CLEANED_PRICE, HUNDRED, "G"));
    String query = "to yen " + word;

    // 1. The visitor searches: all three posts, newest first.
    read(get(LIST_PATH).param("q", query))
        .andExpect(jsonPath(TOTAL).value(THREE_POSTS))
        .andExpect(jsonPath(IDS, contains(cleaned, low, high)));

    // 2. The visitor keeps raw nest: two posts.
    read(get(LIST_PATH).param("q", query).param("productCode", RAW))
        .andExpect(jsonPath(TOTAL).value(TWO_POSTS))
        .andExpect(jsonPath(IDS, contains(low, high)));

    // 3. The visitor filters by another province: no post. With the seller's province: two.
    read(get(LIST_PATH).param("q", query).param("productCode", RAW)
        .param("provinceCode", PROVINCE_KHANH_HOA))
        .andExpect(jsonPath(TOTAL).value(0));
    read(get(LIST_PATH).param("q", query).param("productCode", RAW)
        .param("provinceCode", PROVINCE_KHANH_HOA, PROVINCE_HANOI))
        .andExpect(jsonPath(TOTAL).value(TWO_POSTS));

    // 4. The visitor sorts by price, one post for each page.
    for (int page = 0; page < TWO_POSTS; page++) {
      read(get(LIST_PATH).param("q", query).param("productCode", RAW)
          .param("provinceCode", PROVINCE_HANOI).param("sort", "PRICE_DESC")
          .param("size", "1").param("page", String.valueOf(page)))
          .andExpect(jsonPath(TOTAL).value(TWO_POSTS))
          .andExpect(jsonPath("$.totalPages").value(TWO_POSTS))
          .andExpect(jsonPath(IDS, contains(page == 0 ? high : low)));
    }
  }

  @Test
  void visitorSortsAstoreByPrice() throws Exception {
    String token = stockedSeller();
    long sellerId = products.userId(token);
    int high = create(token, "High", line(RAW, RAW_PRICE_HIGH, HUNDRED, "G"));
    int low = create(token, "Low", line(RAW, RAW_PRICE, HUNDRED, "G"));
    int cleaned = create(token, "Cleaned", line(CLEANED, CLEANED_PRICE, HUNDRED, "G"));

    // 1. The visitor opens the store: newest first.
    read(get(STORE_PATH, sellerId))
        .andExpect(jsonPath(STORE_IDS, contains(cleaned, low, high)));

    // 2. The visitor sorts by price, low to high.
    read(get(STORE_PATH, sellerId).param("sort", "PRICE_ASC"))
        .andExpect(jsonPath(STORE_IDS, contains(low, high, cleaned)));

    // 3. The visitor keeps raw nest, high to low.
    read(get(STORE_PATH, sellerId).param("sort", "PRICE_DESC").param("productCode", RAW))
        .andExpect(jsonPath(STORE_IDS, contains(high, low)))
        .andExpect(jsonPath("$.listings.items", hasSize(TWO_POSTS)))
        .andExpect(jsonPath("$.seller.listingCount").value(THREE_POSTS));
  }

  private String stockedSeller() throws Exception {
    String token = listings.sellerWithLocation();
    listings.setStock(token, RAW, THOUSAND, "G").andExpect(status().isOk());
    listings.setStock(token, CLEANED, THOUSAND, "G").andExpect(status().isOk());
    return token;
  }

  private int create(String token, String title, String lineBody) throws Exception {
    return Math.toIntExact(listings.idOf(listings.create(token, postBody(title, lineBody))));
  }

  private ResultActions read(MockHttpServletRequestBuilder request) throws Exception {
    return mockMvc.perform(request).andExpect(status().isOk());
  }
}
