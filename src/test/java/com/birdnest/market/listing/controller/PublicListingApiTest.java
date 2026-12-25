package com.birdnest.market.listing.controller;

import static com.birdnest.market.listing.ListingTestSupport.line;
import static com.birdnest.market.listing.ListingTestSupport.postBody;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.MutableClock;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.listing.ListingTestSupport;
import com.birdnest.market.product.ProductTestSupport;
import java.util.Collections;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * API tests of the public side of the posts: the list, the post, and the store. No token is sent,
 * except in the test of a bad token.
 */
class PublicListingApiTest extends PostgresTestBase {

  private static final String LIST_PATH = "/api/listings";
  private static final String DETAIL_PATH = "/api/listings/{id}";
  private static final String STORE_PATH = "/api/stores/{sellerId}";
  private static final String ADMIN_LOCK_PATH = "/api/admin/users/{id}/lock";
  private static final String ADMIN_REVOKE_PATH = "/api/admin/users/{id}/seller/revoke";
  private static final String REVOKE_BODY = "{\"reason\":\"Test revoke\"}";
  private static final String RAW = "RAW_NEST";
  private static final String CLEANED = "CLEANED_NEST";
  private static final String THOUSAND = "1000";
  private static final String HUNDRED = "100";
  private static final String ALL_ON_ONE_PAGE = "100";
  private static final String ONE = "1";
  private static final int TWO_ITEMS = 2;
  private static final String PAGE_OVER_MAX = "101";
  private static final String CODE_CHECK = "$.code";
  private static final String SHOP_NAME = "Nest Shop";
  private static final String PERSONAL_NAME = "Test User";
  private static final String ADDRESS = "1 Test Street";
  private static final String PHONE_PREFIX = "+84";
  private static final long RAW_PRICE = 1800000L;
  private static final long CLEANED_PRICE = 2700000L;
  private static final int GRAMS_500 = 500;
  private static final int GRAMS_NONE = 0;
  private static final long MISSING_ID = Long.MAX_VALUE;
  private static final String BAD_TOKEN = "not-a-token";

  private final MockMvc mockMvc;
  private final ListingTestSupport listings;
  private final ProductTestSupport products;
  private final ApiTestSupport support;
  private final AppUserRepository users;
  private final MutableClock clock;

  @Autowired
  PublicListingApiTest(MockMvc mockMvc, ListingTestSupport listings, ProductTestSupport products,
      ApiTestSupport support, AppUserRepository users, MutableClock clock) {
    this.mockMvc = mockMvc;
    this.listings = listings;
    this.products = products;
    this.support = support;
    this.users = users;
    this.clock = clock;
  }

  @BeforeEach
  void useRealClock() {
    // Other tests may leave a fixed clock. The posts of this test must be the newest ones.
    clock.reset();
  }

  @Test
  void listIsNewestFirstAndPaged() throws Exception {
    String token = stockedSeller();
    long sellerId = products.userId(token);
    long older = postOf(token, "Older", line(RAW, RAW_PRICE, HUNDRED, "G"));
    long newer = postOf(token, "Newer", line(RAW, RAW_PRICE, HUNDRED, "G"));

    // The store holds only this seller's posts, so the order and the pages are exact.
    mockMvc.perform(get(STORE_PATH, sellerId).param("size", ONE))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.listings.totalElements").value(TWO_ITEMS))
        .andExpect(jsonPath("$.listings.totalPages").value(TWO_ITEMS))
        .andExpect(jsonPath("$.listings.items[0].id").value(newer));
    mockMvc.perform(get(STORE_PATH, sellerId).param("size", ONE).param("page", ONE))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.listings.items[0].id").value(older));

    // The public list is paged too, and the newest post is on the first page.
    mockMvc.perform(get(LIST_PATH).param("size", ONE))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.page").value(0))
        .andExpect(jsonPath("$.size").value(1))
        .andExpect(jsonPath("$.items[0].id").value(newer));
  }

  @Test
  void badPageIsRejected() throws Exception {
    long sellerId = products.userId(stockedSeller());
    mockMvc.perform(get(LIST_PATH).param("page", "-1"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(CODE_CHECK).value("COM-001"));
    mockMvc.perform(get(LIST_PATH).param("size", "0"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(CODE_CHECK).value("COM-001"));
    mockMvc.perform(get(LIST_PATH).param("size", PAGE_OVER_MAX))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(CODE_CHECK).value("COM-001"));
    mockMvc.perform(get(LIST_PATH).param("page", "abc"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(CODE_CHECK).value("COM-001"));
    mockMvc.perform(get(STORE_PATH, sellerId).param("size", PAGE_OVER_MAX))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(CODE_CHECK).value("COM-001"));
  }

  @Test
  void detailShowsLinesAndEmptyImages() throws Exception {
    String token = stockedSeller();
    long postId = listings.idOf(listings.create(token, postBody("Detail post",
        line(RAW, RAW_PRICE, "500", "G"), line(CLEANED, CLEANED_PRICE, "200", "G"))));

    mockMvc.perform(get(DETAIL_PATH, postId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(postId))
        .andExpect(jsonPath("$.title").value("Detail post"))
        .andExpect(jsonPath("$.description").value("Fresh"))
        .andExpect(jsonPath("$.active").value(true))
        .andExpect(jsonPath("$.lines", hasSize(TWO_ITEMS)))
        .andExpect(jsonPath("$.lines[0].productCode").value(RAW))
        .andExpect(jsonPath("$.lines[0].pricePer100g").value(RAW_PRICE))
        .andExpect(jsonPath("$.lines[0].quantity.grams").value(GRAMS_500))
        .andExpect(jsonPath("$.lines[0].outOfStock").value(false))
        .andExpect(jsonPath("$.images", hasSize(0)))
        .andExpect(jsonPath("$.seller.name").value(SHOP_NAME));
  }

  @Test
  void zeroGramsShowsOutOfStock() throws Exception {
    String token = listings.sellerWithLocation();
    long postId = postOf(token, "Empty post", line(RAW, RAW_PRICE, "0", "G"));

    mockMvc.perform(get(DETAIL_PATH, postId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.lines[0].quantity.grams").value(GRAMS_NONE))
        .andExpect(jsonPath("$.lines[0].outOfStock").value(true));
    mockMvc.perform(get(LIST_PATH).param("size", ALL_ON_ONE_PAGE))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[?(@.id == " + postId + ")].outOfStock", hasItem(true)));
  }

  @Test
  void offPostIsNotFound() throws Exception {
    String token = stockedSeller();
    long postId = postOf(token, "Off post", line(RAW, RAW_PRICE, HUNDRED, "G"));
    listings.setActive(token, postId, false).andExpect(status().isOk());

    mockMvc.perform(get(DETAIL_PATH, postId))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath(CODE_CHECK).value("LST-001"));
    mockMvc.perform(get(DETAIL_PATH, MISSING_ID))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath(CODE_CHECK).value("LST-001"));
    mockMvc.perform(get(LIST_PATH).param("size", ALL_ON_ONE_PAGE))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[?(@.id == " + postId + ")]").isEmpty());
  }

  @Test
  void revokedOrLockedSellerIsHidden() throws Exception {
    String admin = products.adminToken();
    String lockedToken = stockedSeller();
    long lockedPost = postOf(lockedToken, "Locked post", line(RAW, RAW_PRICE, HUNDRED, "G"));
    long lockedId = products.userId(lockedToken);
    mockMvc.perform(post(ADMIN_LOCK_PATH, lockedId)
            .header(AUTHORIZATION, support.bearer(admin)))
        .andExpect(status().isOk());
    assertHidden(lockedPost, lockedId);

    String revokedToken = stockedSeller();
    long revokedPost = postOf(revokedToken, "Revoked post", line(RAW, RAW_PRICE, HUNDRED, "G"));
    long revokedId = products.userId(revokedToken);
    mockMvc.perform(post(ADMIN_REVOKE_PATH, revokedId)
            .header(AUTHORIZATION, support.bearer(admin))
            .contentType(MediaType.APPLICATION_JSON)
            .content(REVOKE_BODY))
        .andExpect(status().isOk());
    assertHidden(revokedPost, revokedId);
  }

  @Test
  void storeFiltersByType() throws Exception {
    String token = stockedSeller();
    long sellerId = products.userId(token);
    long rawPost = postOf(token, "Raw only", line(RAW, RAW_PRICE, HUNDRED, "G"));
    long cleanedPost = postOf(token, "Cleaned only", line(CLEANED, CLEANED_PRICE, HUNDRED, "G"));

    mockMvc.perform(get(STORE_PATH, sellerId).param("productCode", RAW))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.seller.listingCount").value(TWO_ITEMS))
        .andExpect(jsonPath("$.listings.totalElements").value(1))
        .andExpect(jsonPath("$.listings.items[0].id").value(rawPost));
    mockMvc.perform(get(STORE_PATH, sellerId).param("productCode", CLEANED))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.listings.totalElements").value(1))
        .andExpect(jsonPath("$.listings.items[0].id").value(cleanedPost));
    mockMvc.perform(get(STORE_PATH, sellerId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.listings.totalElements").value(TWO_ITEMS));
  }

  @Test
  void storeOfNonSellerIsNotFound() throws Exception {
    long userId = products.saveUser(false);

    mockMvc.perform(get(STORE_PATH, userId))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath(CODE_CHECK).value("LST-005"));
    mockMvc.perform(get(STORE_PATH, MISSING_ID))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath(CODE_CHECK).value("LST-005"));
  }

  @Test
  void storeOfSellerWithoutPostsIsEmpty() throws Exception {
    long sellerId = products.userId(products.newSellerToken());

    mockMvc.perform(get(STORE_PATH, sellerId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.seller.name").value(SHOP_NAME))
        .andExpect(jsonPath("$.seller.listingCount").value(0))
        .andExpect(jsonPath("$.listings.items", hasSize(0)));
  }

  @Test
  void storeUnknownProductCodeIsRejected() throws Exception {
    long sellerId = products.userId(stockedSeller());

    mockMvc.perform(get(STORE_PATH, sellerId).param("productCode", "CARROT"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath(CODE_CHECK).value("PRD-001"));
  }

  @Test
  void storeLongProductCodeIsRejected() throws Exception {
    long sellerId = products.userId(stockedSeller());
    String longCode = String.join("", Collections.nCopies(ValidationLimits.KEY_MAX + 1, "A"));

    mockMvc.perform(get(STORE_PATH, sellerId).param("productCode", longCode))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(CODE_CHECK).value("COM-001"));
  }

  @Test
  void publicResponseHasNoPhoneOrAddress() throws Exception {
    String token = stockedSeller();
    long sellerId = products.userId(token);
    long postId = postOf(token, "Public post", line(RAW, RAW_PRICE, HUNDRED, "G"));
    String phone = users.findById(sellerId).map(AppUser::getPhone).orElseThrow(
        IllegalStateException::new);
    String localPhone = "0" + phone.substring(PHONE_PREFIX.length());

    assertNoPersonalData(mockMvc.perform(get(DETAIL_PATH, postId)), phone, localPhone);
    assertNoPersonalData(mockMvc.perform(get(STORE_PATH, sellerId)), phone, localPhone);
    assertNoPersonalData(
        mockMvc.perform(get(LIST_PATH).param("size", ALL_ON_ONE_PAGE)), phone, localPhone);
  }

  /** Checks that a public response has no phone, no street address, and no personal name. */
  private static void assertNoPersonalData(ResultActions response, String phone,
      String localPhone) throws Exception {
    response.andExpect(status().isOk())
        .andExpect(content().string(not(containsString(phone))))
        .andExpect(content().string(not(containsString(localPhone))))
        .andExpect(content().string(not(containsString(PERSONAL_NAME))))
        .andExpect(content().string(not(containsString(ADDRESS))));
  }

  @Test
  void publicPathWithBadTokenIsUnauthorized() throws Exception {
    mockMvc.perform(get(LIST_PATH).header(AUTHORIZATION, support.bearer(BAD_TOKEN)))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath(CODE_CHECK).value("AUTH-001"));
  }

  @Test
  void detailWithTextIdIsRejected() throws Exception {
    mockMvc.perform(get(DETAIL_PATH, "abc"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(CODE_CHECK).value("COM-001"));
  }

  /** Checks that a post and its store are hidden from the public paths. */
  private void assertHidden(long postId, long sellerId) throws Exception {
    mockMvc.perform(get(DETAIL_PATH, postId))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath(CODE_CHECK).value("LST-001"));
    mockMvc.perform(get(STORE_PATH, sellerId))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath(CODE_CHECK).value("LST-005"));
    mockMvc.perform(get(LIST_PATH).param("size", ALL_ON_ONE_PAGE))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[?(@.id == " + postId + ")]").isEmpty());
  }

  /** Makes a seller with stock of 1,000 g for each type. */
  private String stockedSeller() throws Exception {
    String token = listings.sellerWithLocation();
    listings.setStock(token, RAW, THOUSAND, "G").andExpect(status().isOk());
    listings.setStock(token, CLEANED, THOUSAND, "G").andExpect(status().isOk());
    return token;
  }

  /** Creates a switched-on post and returns its ID. */
  private long postOf(String token, String title, String lineBody) throws Exception {
    return listings.idOf(listings.create(token, postBody(title, lineBody)));
  }
}
