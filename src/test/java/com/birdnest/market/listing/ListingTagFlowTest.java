package com.birdnest.market.listing;

import static com.birdnest.market.listing.ListingTestSupport.line;
import static com.birdnest.market.listing.ListingTestSupport.postBody;
import static com.birdnest.market.listing.ListingTestSupport.promotionBody;
import static com.birdnest.market.listing.ListingTestSupport.specialTag;
import static com.birdnest.market.listing.ListingTestSupport.withTags;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItems;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.MutableClock;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.product.ProductTestSupport;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

/** The flows of the design: the admin promotes, the seller tags, and the visitor reads. */
class ListingTagFlowTest extends PostgresTestBase {

  private static final String LIST_PATH = "/api/listings";
  private static final String DETAIL_PATH = "/api/listings/{id}";
  private static final long PRICE = 1800000L;
  private static final int PRIORITY = 80;
  private static final Duration STEP = Duration.ofMinutes(5);

  private final MockMvc mockMvc;
  private final ListingTestSupport listings;
  private final ProductTestSupport products;
  private final ApiTestSupport support;
  private final MutableClock clock;

  @Autowired
  ListingTagFlowTest(MockMvc mockMvc, ListingTestSupport listings,
      ProductTestSupport products, ApiTestSupport support, MutableClock clock) {
    this.support = support;
    this.clock = clock;
    this.mockMvc = mockMvc;
    this.listings = listings;
    this.products = products;
  }

  @Test
  void adminPromotesPost() throws Exception {
    String admin = products.adminToken();
    long postId = post(listings.sellerWithLocation(), "Promote");
    listings.promotion(admin, postId)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.priority").value(0));

    listings.promote(admin, postId,
            promotionBody(PRIORITY, null, specialTag("FEATURED", null)))
        .andExpect(status().isOk());

    listings.promotion(admin, postId)
        .andExpect(jsonPath("$.priority").value(PRIORITY))
        .andExpect(jsonPath("$.specialTags[*].code", contains("FEATURED")));
    mockMvc.perform(get(DETAIL_PATH, postId))
        .andExpect(jsonPath("$.tags[*].code", contains("FEATURED")));
    mockMvc.perform(get("/api/admin/promotion-changes").param("listingId", "" + postId)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(admin)))
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.items[0].after", containsString("FEATURED")));
  }

  @Test
  void holidayTagShowsOnlyInItsPeriod() throws Exception {
    String admin = products.adminToken();
    String code = listings.newTag(admin, true);
    Instant start = clock.instant().plus(STEP);
    listings.setTagPeriod(admin, code, start, start.plus(STEP));
    long postId = post(listings.sellerWithLocation(), "Holiday");
    listings.promote(admin, postId, promotionBody(0, null, specialTag(code, null)))
        .andExpect(status().isOk());
    try {
      assertShown(code);
      clock.setInstant(start);
      assertShown(code, postId);
      clock.setInstant(start.plus(STEP));
      assertShown(code);
    } finally {
      clock.reset();
    }
  }

  private void assertShown(String code, long... ids) throws Exception {
    mockMvc.perform(get(LIST_PATH).param("tagCode", code))
        .andExpect(jsonPath("$.totalElements").value(ids.length));
  }

  @Test
  void sellerSetsCommonTags() throws Exception {
    String token = listings.sellerWithLocation();
    long postId = post(token, "Tag");
    mockMvc.perform(get("/api/tags"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[*].code", hasItems("GIFT", "FEATURED")));

    listings.update(token, postId, withTags(body("Tag"), "FEATURED"))
        .andExpect(status().isForbidden());
    mockMvc.perform(get(DETAIL_PATH, postId)).andExpect(jsonPath("$.tags").isEmpty());
    listings.update(token, postId, withTags(body("Tag"), "GIFT"))
        .andExpect(status().isOk());

    mockMvc.perform(get(DETAIL_PATH, postId))
        .andExpect(jsonPath("$.tags[*].code", contains("GIFT")));
  }

  @Test
  void visitorSeesChosenPostsFirst() throws Exception {
    String admin = products.adminToken();
    String code = listings.newTag(admin, true);
    String token = listings.sellerWithLocation();
    long first = post(token, "First");
    long second = post(token, "Second");
    mockMvc.perform(get(LIST_PATH).param("tagCode", "NOPE")).andExpect(status().isNotFound());
    listings.promote(admin, first, promotionBody(PRIORITY, null, specialTag(code, null)))
        .andExpect(status().isOk());
    listings.promote(admin, second, promotionBody(0, null, specialTag(code, null)))
        .andExpect(status().isOk());

    mockMvc.perform(get(LIST_PATH).param("tagCode", code).param("sort", "PRIORITY")
            .param("size", "10"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[*].id", contains((int) first, (int) second)))
        .andExpect(jsonPath("$.items[0].tags[*].code", contains(code)));
  }

  private long post(String token, String title) throws Exception {
    return listings.idOf(listings.create(token, body(title)).andExpect(status().isCreated()));
  }

  private static String body(String title) {
    return postBody(title, line("RAW_NEST", PRICE, "0", "G"));
  }
}
