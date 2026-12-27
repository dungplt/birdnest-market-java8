package com.birdnest.market.listing.controller;

import static com.birdnest.market.listing.ListingTestSupport.line;
import static com.birdnest.market.listing.ListingTestSupport.postBody;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.listing.ListingTestSupport;
import com.birdnest.market.product.ProductTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** API tests of the seller side of the posts. */
class SellerListingApiTest extends PostgresTestBase {

  private static final String LISTINGS_PATH = "/api/seller/listings";
  private static final String LISTING_PATH = "/api/seller/listings/{id}";
  private static final String ACTIVE_PATH = "/api/seller/listings/{id}/active";
  private static final String RAW = "RAW_NEST";
  private static final String CLEANED = "CLEANED_NEST";
  private static final long RAW_MIN_PRICE = 1800000L;
  private static final long CLEANED_PRICE = 2700000L;
  private static final long TOO_LOW_PRICE = 1000L;
  private static final long MISSING_ID = Long.MAX_VALUE;
  private static final String THOUSAND = "1000";
  private static final int OWN_POSTS = 2;
  private static final long GRAMS_500 = 500L;
  private static final long GRAMS_300 = 300L;

  private final MockMvc mockMvc;
  private final ListingTestSupport listings;
  private final ProductTestSupport products;

  @Autowired
  SellerListingApiTest(MockMvc mockMvc, ListingTestSupport listings,
      ProductTestSupport products) {
    this.mockMvc = mockMvc;
    this.listings = listings;
    this.products = products;
  }

  @Test
  void sellerCreatesPost() throws Exception {
    String token = listings.sellerWithLocation();
    listings.setStock(token, RAW, THOUSAND, "G").andExpect(status().isOk());

    listings.create(token, postBody("Nest post", line(RAW, RAW_MIN_PRICE, "500", "G")))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.title").value("Nest post"))
        .andExpect(jsonPath("$.description").value("Fresh"))
        .andExpect(jsonPath("$.active").value(true))
        .andExpect(jsonPath("$.lines", hasSize(1)))
        .andExpect(jsonPath("$.lines[0].productCode").value(RAW))
        .andExpect(jsonPath("$.lines[0].pricePer100g").value(RAW_MIN_PRICE))
        .andExpect(jsonPath("$.lines[0].quantity.grams").value(GRAMS_500))
        .andExpect(jsonPath("$.lines[0].outOfStock").value(false))
        .andExpect(jsonPath("$.images", hasSize(0)))
        .andExpect(jsonPath("$.seller.name").value("Nest Shop"))
        .andExpect(jsonPath("$.seller.province.code").value("01"))
        .andExpect(jsonPath("$.seller.commune.code").value("00004"))
        .andExpect(jsonPath("$.createdAt").isNotEmpty());
  }

  @Test
  void missingPriceUsesSellerPrice() throws Exception {
    String token = listings.sellerWithLocation();
    listings.setStock(token, RAW, THOUSAND, "G").andExpect(status().isOk());
    listings.setPrice(token, RAW, RAW_MIN_PRICE).andExpect(status().isOk());

    listings.create(token, postBody("Seller price", line(RAW, null, "500", "G")))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.lines[0].pricePer100g").value(RAW_MIN_PRICE));
  }

  @Test
  void noPriceAnywhereIsRejected() throws Exception {
    String token = listings.sellerWithLocation();

    listings.create(token, postBody("No price", line(RAW, null, "500", "G")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
  }

  @Test
  void editWithoutPriceKeepsLinePrice() throws Exception {
    String token = listings.sellerWithLocation();
    listings.setStock(token, RAW, THOUSAND, "G").andExpect(status().isOk());
    long id = listings.idOf(listings.create(token,
        postBody("Keep price", line(RAW, RAW_MIN_PRICE, "500", "G"))));

    listings.update(token, id, postBody("Keep price", line(RAW, null, "300", "G")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.lines[0].pricePer100g").value(RAW_MIN_PRICE))
        .andExpect(jsonPath("$.lines[0].quantity.grams").value(GRAMS_300));
  }

  @Test
  void priceBelowMinimumIsRejected() throws Exception {
    String token = listings.sellerWithLocation();

    listings.create(token, postBody("Cheap", line(RAW, TOO_LOW_PRICE, "500", "G")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("PRD-002"));
  }

  @Test
  void badQuantityIsRejected() throws Exception {
    String token = listings.sellerWithLocation();

    listings.create(token, postBody("Odd", line(RAW, RAW_MIN_PRICE, "30", "G")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("PRD-003"));
  }

  @Test
  void repeatedTypeOrWrongLineCountIsRejected() throws Exception {
    String token = listings.sellerWithLocation();

    listings.create(token, postBody("Twice",
            line(RAW, RAW_MIN_PRICE, "500", "G"),
            line(RAW, RAW_MIN_PRICE, "100", "G")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
    listings.create(token, "{\"title\":\"None\",\"lines\":[]}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
    listings.create(token, postBody("Three",
            line(RAW, RAW_MIN_PRICE, "500", "G"),
            line(CLEANED, CLEANED_PRICE, "500", "G"),
            line(RAW, RAW_MIN_PRICE, "500", "G")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
  }

  @Test
  void createWithTwoLinesIsRefused() throws Exception {
    String token = stockedWithBothTypes();

    listings.create(token, postBody("Both",
            line(RAW, RAW_MIN_PRICE, "500", "G"),
            line(CLEANED, CLEANED_PRICE, "200", "G")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
    listings.listOwn(token).andExpect(jsonPath("$.items", hasSize(0)));
  }

  @Test
  void updateWithTwoLinesIsRefused() throws Exception {
    String token = stockedWithBothTypes();
    long id = listings.idOf(listings.create(token,
        postBody("One", line(RAW, RAW_MIN_PRICE, "500", "G"))));

    listings.update(token, id, postBody("Both",
            line(RAW, RAW_MIN_PRICE, "500", "G"),
            line(CLEANED, CLEANED_PRICE, "200", "G")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
    listings.listOwn(token)
        .andExpect(jsonPath("$.items[0].title").value("One"))
        .andExpect(jsonPath("$.items[0].lines", hasSize(1)));
  }

  @Test
  void updateCanChangeTheType() throws Exception {
    String token = stockedWithBothTypes();
    long id = listings.idOf(listings.create(token,
        postBody("Change", line(RAW, RAW_MIN_PRICE, "500", "G"))));

    listings.update(token, id, postBody("Change", line(CLEANED, CLEANED_PRICE, "200", "G")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.lines", hasSize(1)))
        .andExpect(jsonPath("$.lines[0].productCode").value(CLEANED));
    listings.listOwn(token)
        .andExpect(jsonPath("$.items[0].lines", hasSize(1)))
        .andExpect(jsonPath("$.items[0].lines[0].productCode").value(CLEANED));
  }

  private String stockedWithBothTypes() throws Exception {
    String token = listings.sellerWithLocation();
    listings.setStock(token, RAW, THOUSAND, "G").andExpect(status().isOk());
    listings.setStock(token, CLEANED, THOUSAND, "G").andExpect(status().isOk());
    return token;
  }

  @Test
  void badTitleIsRejected() throws Exception {
    String token = listings.sellerWithLocation();
    String longTitle = String.format("%" + (ValidationLimits.TITLE_MAX + 1) + "s", "")
        .replace(' ', 'A');

    listings.create(token, postBody("", line(RAW, RAW_MIN_PRICE, "500", "G")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
    listings.create(token, postBody(longTitle, line(RAW, RAW_MIN_PRICE, "500", "G")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
  }

  @Test
  void createWithoutLocationIsRejected() throws Exception {
    String token = products.newSellerToken();

    listings.create(token, postBody("No place", line(RAW, RAW_MIN_PRICE, "500", "G")))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("LST-004"));
  }

  @Test
  void postsAboveStockAreRejected() throws Exception {
    String token = listings.sellerWithLocation();
    listings.setStock(token, RAW, THOUSAND, "G").andExpect(status().isOk());

    listings.create(token, postBody("First", line(RAW, RAW_MIN_PRICE, "600", "G")))
        .andExpect(status().isCreated());
    listings.create(token, postBody("Second", line(RAW, RAW_MIN_PRICE, "500", "G")))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("LST-002"));
  }

  @Test
  void offPostHoldsNoStock() throws Exception {
    String token = listings.sellerWithLocation();
    listings.setStock(token, RAW, THOUSAND, "G").andExpect(status().isOk());
    long first = listings.idOf(listings.create(token,
        postBody("Full", line(RAW, RAW_MIN_PRICE, THOUSAND, "G"))));

    listings.setActive(token, first, false)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.active").value(false));
    listings.create(token, postBody("Again", line(RAW, RAW_MIN_PRICE, THOUSAND, "G")))
        .andExpect(status().isCreated());
  }

  @Test
  void switchOnWithoutStockIsRejected() throws Exception {
    String token = listings.sellerWithLocation();
    listings.setStock(token, RAW, THOUSAND, "G").andExpect(status().isOk());
    long first = listings.idOf(listings.create(token,
        postBody("First", line(RAW, RAW_MIN_PRICE, THOUSAND, "G"))));
    listings.setActive(token, first, false).andExpect(status().isOk());
    listings.create(token, postBody("Second", line(RAW, RAW_MIN_PRICE, THOUSAND, "G")))
        .andExpect(status().isCreated());

    listings.setActive(token, first, true)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("LST-002"));
  }

  @Test
  void editOfOtherSellerPostIsNotFound() throws Exception {
    String owner = listings.sellerWithLocation();
    String other = listings.sellerWithLocation();
    listings.setStock(owner, RAW, THOUSAND, "G").andExpect(status().isOk());
    long id = listings.idOf(listings.create(owner,
        postBody("Mine", line(RAW, RAW_MIN_PRICE, "500", "G"))));

    listings.update(other, id, postBody("Stolen", line(RAW, RAW_MIN_PRICE, "500", "G")))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("LST-001"));
    listings.setActive(other, id, false)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("LST-001"));
    listings.update(other, MISSING_ID, postBody("Missing", line(RAW, RAW_MIN_PRICE, "500", "G")))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("LST-001"));
  }

  @Test
  void nonSellerIsForbidden() throws Exception {
    String token = products.newUserToken();

    listings.create(token, postBody("Buyer", line(RAW, RAW_MIN_PRICE, "500", "G")))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("AUTH-002"));
  }

  @Test
  void sellerEndpointsWithoutTokenAreUnauthorized() throws Exception {
    String body = postBody("Anon", line(RAW, RAW_MIN_PRICE, "500", "G"));

    mockMvc.perform(get(LISTINGS_PATH))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTH-001"));
    mockMvc.perform(post(LISTINGS_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTH-001"));
    mockMvc.perform(put(LISTING_PATH, MISSING_ID)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTH-001"));
    mockMvc.perform(put(ACTIVE_PATH, MISSING_ID)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"active\":false}"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTH-001"));
  }

  @Test
  void ownListShowsOffPosts() throws Exception {
    String token = listings.sellerWithLocation();
    listings.setStock(token, RAW, THOUSAND, "G").andExpect(status().isOk());
    long first = listings.idOf(listings.create(token,
        postBody("Older", line(RAW, RAW_MIN_PRICE, "100", "G"))));
    listings.create(token, postBody("Newer", line(RAW, RAW_MIN_PRICE, "100", "G")))
        .andExpect(status().isCreated());
    listings.setActive(token, first, false).andExpect(status().isOk());

    listings.listOwn(token)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items", hasSize(OWN_POSTS)))
        .andExpect(jsonPath("$.items[0].title").value("Newer"))
        .andExpect(jsonPath("$.items[0].active").value(true))
        .andExpect(jsonPath("$.items[1].title").value("Older"))
        .andExpect(jsonPath("$.items[1].active").value(false));
  }
}
