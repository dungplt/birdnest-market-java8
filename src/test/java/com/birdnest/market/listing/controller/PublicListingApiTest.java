package com.birdnest.market.listing.controller;

import static com.birdnest.market.listing.ListingTestSupport.line;
import static com.birdnest.market.listing.ListingTestSupport.photoLink;
import static com.birdnest.market.listing.ListingTestSupport.postBody;
import static com.birdnest.market.listing.ListingTestSupport.promotionBody;
import static com.birdnest.market.listing.ListingTestSupport.specialTag;
import static com.birdnest.market.listing.ListingTestSupport.withImages;
import static com.birdnest.market.listing.ListingTestSupport.withTags;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.entity.SellerRequest;
import com.birdnest.market.account.entity.SellerRequestStatus;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.account.repository.SellerRequestRepository;
import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.MutableClock;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.listing.ListingTestSupport;
import com.birdnest.market.location.dto.LocationRequest;
import com.birdnest.market.location.repository.CommuneRepository;
import com.birdnest.market.location.service.LocationService;
import com.birdnest.market.product.ProductTestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import java.text.Normalizer;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import javax.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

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
  private static final String PROVINCE_HANOI = "01";
  private static final String PROVINCE_KHANH_HOA = "56";
  private static final String PARAM_Q = "q";
  private static final String PARAM_SORT = "sort";
  private static final String PARAM_PROVINCE = "provinceCode";
  private static final String PRICE_ASC = "PRICE_ASC";
  private static final String PRICE_DESC = "PRICE_DESC";
  private static final long STEP = 100000L;
  private static final long PRICE_2 = 2000000L;
  private static final long PRICE_3 = 2100000L;
  private static final long PRICE_4 = 2200000L;
  private static final int PHOTO_POSTS = 3;

  private static final String PARAM_TAG = "tagCode";
  private static final String PRIORITY = "PRIORITY";
  private static final int LOW = 10;
  private static final int HIGH = 90;
  private static final Duration SOON = Duration.ofMinutes(1);
  private static final Duration LATER = Duration.ofMinutes(2);

  private final MockMvc mockMvc;
  private final ListingTestSupport listings;
  private final ProductTestSupport products;
  private final ApiTestSupport support;
  private final AppUserRepository users;
  private final MutableClock clock;
  private final SellerRequestRepository sellerRequests;
  private final CommuneRepository communes;
  private final LocationService locations;
  private final EntityManagerFactory entityManagerFactory;

  @Autowired
  PublicListingApiTest(MockMvc mockMvc, ListingTestSupport listings, ProductTestSupport products,
      ApiTestSupport support, AppUserRepository users, MutableClock clock,
      SellerRequestRepository sellerRequests, CommuneRepository communes,
      LocationService locations, EntityManagerFactory entityManagerFactory) {
    this.entityManagerFactory = entityManagerFactory;
    this.mockMvc = mockMvc;
    this.listings = listings;
    this.products = products;
    this.support = support;
    this.users = users;
    this.clock = clock;
    this.sellerRequests = sellerRequests;
    this.communes = communes;
    this.locations = locations;
  }

  @BeforeEach
  @AfterEach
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

  /** A position above the integer limit gave a 500, or the wrong posts when it wrapped around. */
  @Test
  void hugePageIsRejected() throws Exception {
    long sellerId = products.userId(stockedSeller());
    for (String path : Arrays.asList(LIST_PATH, "/api/stores/" + sellerId)) {
      for (String page : Arrays.asList("2147483647", "214748365")) {
        mockMvc.perform(get(path).param("page", page).param("size", "20"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath(CODE_CHECK).value("COM-001"));
      }
      mockMvc.perform(get(path).param("page", "107374182").param("size", "20"))
          .andExpect(status().isOk());
    }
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
        line(RAW, RAW_PRICE, "500", "G"))));

    mockMvc.perform(get(DETAIL_PATH, postId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(postId))
        .andExpect(jsonPath("$.title").value("Detail post"))
        .andExpect(jsonPath("$.description").value("Fresh"))
        .andExpect(jsonPath("$.active").value(true))
        .andExpect(jsonPath("$.lines", hasSize(1)))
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
  void offPostOpensOnlyByItsLink() throws Exception {
    String token = stockedSeller();
    long sellerId = products.userId(token);
    long postId = offPostOf(token);

    mockMvc.perform(get(DETAIL_PATH, postId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.title").value("Off post"))
        .andExpect(jsonPath("$.active").value(false));
    mockMvc.perform(get(STORE_PATH, sellerId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.seller.listingCount").value(0))
        .andExpect(jsonPath("$.listings.totalElements").value(0));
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
    long lockedOffPost = offPostOf(lockedToken);
    long lockedId = products.userId(lockedToken);
    mockMvc.perform(post(ADMIN_LOCK_PATH, lockedId)
            .header(AUTHORIZATION, support.bearer(admin)))
        .andExpect(status().isOk());
    assertHidden(lockedPost, lockedId);
    assertHidden(lockedOffPost, lockedId);

    String revokedToken = stockedSeller();
    long revokedPost = postOf(revokedToken, "Revoked post", line(RAW, RAW_PRICE, HUNDRED, "G"));
    long revokedOffPost = offPostOf(revokedToken);
    long revokedId = products.userId(revokedToken);
    mockMvc.perform(post(ADMIN_REVOKE_PATH, revokedId)
            .header(AUTHORIZATION, support.bearer(admin))
            .contentType(MediaType.APPLICATION_JSON)
            .content(REVOKE_BODY))
        .andExpect(status().isOk());
    assertHidden(revokedPost, revokedId);
    assertHidden(revokedOffPost, revokedId);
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

  @Test
  void searchIgnoresAccentsAndCase() throws Exception {
    String word = word();
    String token = stockedSeller();
    long postId = postOf(token, "Tổ yến " + word, line(RAW, RAW_PRICE, HUNDRED, "G"));

    assertIds(search("to yen " + word), postId);
    assertIds(search("TỔ YẾN " + word.toUpperCase()), postId);
    assertIds(search(Normalizer.normalize("tổ yến " + word, Normalizer.Form.NFD)), postId);
  }

  @Test
  void searchFindsDstroke() throws Exception {
    String word = word();
    String token = stockedSeller();
    long postId = postOf(token, "Đặc biệt " + word, line(RAW, RAW_PRICE, HUNDRED, "G"));

    assertIds(search("dac biet " + word), postId);
    assertIds(search("đặc " + word), postId);
  }

  @Test
  void searchMatchesSellerName() throws Exception {
    String word = word();
    String token = listings.sellerWithLocation();
    final long postId = postOf(token, "Plain " + word, line(RAW, RAW_PRICE, "0", "G"));
    String shop = word();
    String namedToken = products.newSellerToken("Yến Sào " + shop);
    listings.setLocation(namedToken).andExpect(status().isOk());
    long namedPost = postOf(namedToken, "Plain " + word, line(RAW, RAW_PRICE, "0", "G"));

    assertIds(search("yen sao " + shop), namedPost);
    // One word from the title and one from the seller name.
    assertIds(search(word + " " + shop), namedPost);
    assertIds(search(word), namedPost, postId);
  }

  @Test
  void searchUsesNewestApprovedName() throws Exception {
    String oldName = word();
    String newName = word();
    String token = products.newSellerToken(oldName);
    listings.setLocation(token).andExpect(status().isOk());
    long postId = postOf(token, "Renamed shop", line(RAW, RAW_PRICE, "0", "G"));
    long sellerId = products.userId(token);
    saveRequest(sellerId, newName, SellerRequestStatus.APPROVED);
    // A newer request that is not approved does not change the name.
    String rejected = word();
    saveRequest(sellerId, rejected, SellerRequestStatus.REJECTED);

    assertIds(search(newName), postId);
    assertIds(search(oldName));
    assertIds(search(rejected));
  }

  @Test
  void searchNeedsAllWordsInAnyOrder() throws Exception {
    String word = word();
    String token = stockedSeller();
    long postId = postOf(token, word + " premium nest", line(RAW, RAW_PRICE, HUNDRED, "G"));

    // Parts of words, any order, with a control character and other spaces between them.
    assertIds(search("nest\u0000\u00a0 prem\t" + word.substring(1)), postId);
    assertIds(search(word + " premium carrot"));
  }

  @Test
  void searchTreatsWildcardsAsText() throws Exception {
    String word = word();
    String token = stockedSeller();
    final long percent = postOf(token, word + " 100% a_b", line(RAW, RAW_PRICE, HUNDRED, "G"));
    final long plain = postOf(token, word + " 100x axb", line(RAW, RAW_PRICE, HUNDRED, "G"));

    assertIds(search(word + " %"), percent);
    assertIds(search(word + " a_b"), percent);
    assertIds(search(word + " _"), percent);
    assertIds(search(word), plain, percent);
  }

  @Test
  void blankSearchReturnsAll() throws Exception {
    postOf(stockedSeller(), "Any post", line(RAW, RAW_PRICE, HUNDRED, "G"));
    long total = read(get(LIST_PATH)).get("totalElements").asLong();

    for (String blank : Arrays.asList("", "   ", "\t\n", "\u0000")) {
      assertEquals(total, search(blank).get("totalElements").asLong());
    }
  }

  @Test
  void searchTextTooLongIsRejected() throws Exception {
    String atLimit = String.join("", Collections.nCopies(ValidationLimits.SEARCH_MAX, "a"));

    mockMvc.perform(get(LIST_PATH).param(PARAM_Q, atLimit)).andExpect(status().isOk());
    mockMvc.perform(get(LIST_PATH).param(PARAM_Q, atLimit + "a"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(CODE_CHECK).value("COM-001"));
  }

  @Test
  void searchHidesInactiveRevokedAndLocked() throws Exception {
    String word = word();
    String admin = products.adminToken();
    String token = stockedSeller();
    final long shown = postOf(token, "Shown " + word, line(RAW, RAW_PRICE, HUNDRED, "G"));
    long off = postOf(token, "Off " + word, line(RAW, RAW_PRICE, HUNDRED, "G"));
    listings.setActive(token, off, false).andExpect(status().isOk());
    String lockedToken = stockedSeller();
    postOf(lockedToken, "Locked " + word, line(RAW, RAW_PRICE, HUNDRED, "G"));
    mockMvc.perform(post(ADMIN_LOCK_PATH, products.userId(lockedToken))
            .header(AUTHORIZATION, support.bearer(admin)))
        .andExpect(status().isOk());
    String revokedToken = stockedSeller();
    postOf(revokedToken, "Revoked " + word, line(RAW, RAW_PRICE, HUNDRED, "G"));
    mockMvc.perform(post(ADMIN_REVOKE_PATH, products.userId(revokedToken))
            .header(AUTHORIZATION, support.bearer(admin))
            .contentType(MediaType.APPLICATION_JSON)
            .content(REVOKE_BODY))
        .andExpect(status().isOk());

    assertIds(search(word), shown);
  }

  @Test
  void sortsByPriceBothWaysWithOutOfStockLast() throws Exception {
    String word = word();
    String token = stockedSeller();
    long emptyCheap = postOf(token, word, line(RAW, RAW_PRICE, "0", "G"));
    long high = postOf(token, word, line(RAW, PRICE_3, HUNDRED, "G"));
    long low = postOf(token, word, line(RAW, RAW_PRICE + STEP, HUNDRED, "G"));
    long emptyDear = postOf(token, word, line(RAW, PRICE_4, "0", "G"));
    long middle = postOf(token, word, line(RAW, PRICE_2, HUNDRED, "G"));

    assertIds(search(word, PRICE_ASC), low, middle, high, emptyCheap, emptyDear);
    assertIds(search(word, PRICE_DESC), high, middle, low, emptyDear, emptyCheap);
  }

  @Test
  void equalPricesShowNewestFirst() throws Exception {
    String word = word();
    String token = stockedSeller();
    long older = postOf(token, word, line(RAW, RAW_PRICE, HUNDRED, "G"));
    long newer = postOf(token, word, line(RAW, RAW_PRICE, HUNDRED, "G"));

    assertIds(search(word, PRICE_ASC), newer, older);
    assertIds(search(word, PRICE_DESC), newer, older);
  }

  @Test
  void defaultOrderIsNewestFirst() throws Exception {
    String word = word();
    String token = stockedSeller();
    long older = postOf(token, word, line(RAW, RAW_PRICE, HUNDRED, "G"));
    long newer = postOf(token, word, line(RAW, RAW_PRICE + STEP, "0", "G"));

    assertIds(search(word), newer, older);
    assertIds(search(word, "NEWEST"), newer, older);
  }

  @Test
  void unknownSortIsRejected() throws Exception {
    mockMvc.perform(get(LIST_PATH).param(PARAM_SORT, "CHEAPEST"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(CODE_CHECK).value("COM-001"));
  }

  @Test
  void filtersByType() throws Exception {
    String word = word();
    String token = stockedSeller();
    long raw = postOf(token, word, line(RAW, RAW_PRICE, HUNDRED, "G"));
    long cleaned = postOf(token, word, line(CLEANED, CLEANED_PRICE, HUNDRED, "G"));

    assertIds(read(get(LIST_PATH).param(PARAM_Q, word).param("productCode", RAW)), raw);
    assertIds(read(get(LIST_PATH).param(PARAM_Q, word).param("productCode", CLEANED)), cleaned);
    assertIds(search(word), cleaned, raw);
  }

  @Test
  void unknownTypeIsNotFound() throws Exception {
    mockMvc.perform(get(LIST_PATH).param("productCode", "CARROT"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath(CODE_CHECK).value("PRD-001"));
    String longCode = String.join("", Collections.nCopies(ValidationLimits.KEY_MAX + 1, "A"));
    mockMvc.perform(get(LIST_PATH).param("productCode", longCode))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(CODE_CHECK).value("COM-001"));
  }

  @Test
  void filtersByOneAndSeveralProvinces() throws Exception {
    String word = word();
    final long hanoi = postOf(stockedSeller(), word, line(RAW, RAW_PRICE, HUNDRED, "G"));
    String token = stockedSeller();
    LocationRequest location = new LocationRequest();
    location.setProvinceCode(PROVINCE_KHANH_HOA);
    location.setCommuneCode(
        communes.findByProvinceCodeOrderByCodeAsc(PROVINCE_KHANH_HOA).get(0).getCode());
    locations.setOwnLocation(products.userId(token), location);
    long khanhHoa = postOf(token, word, line(RAW, RAW_PRICE, HUNDRED, "G"));

    assertIds(read(get(LIST_PATH).param(PARAM_Q, word)
        .param(PARAM_PROVINCE, PROVINCE_HANOI)), hanoi);
    assertIds(read(get(LIST_PATH).param(PARAM_Q, word)
        .param(PARAM_PROVINCE, PROVINCE_KHANH_HOA, PROVINCE_KHANH_HOA)), khanhHoa);
    assertIds(read(get(LIST_PATH).param(PARAM_Q, word)
        .param(PARAM_PROVINCE, PROVINCE_HANOI, PROVINCE_KHANH_HOA)), khanhHoa, hanoi);
  }

  @Test
  void unknownProvinceIsRejected() throws Exception {
    for (String code : Arrays.asList("999", "0\u00001")) {
      mockMvc.perform(get(LIST_PATH).param(PARAM_PROVINCE, PROVINCE_HANOI, code))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath(CODE_CHECK).value("LOC-001"));
    }
  }

  @Test
  void storeSortsByPrice() throws Exception {
    String token = stockedSeller();
    long sellerId = products.userId(token);
    long empty = postOf(token, "Empty", line(RAW, RAW_PRICE, "0", "G"));
    long high = postOf(token, "High", line(RAW, RAW_PRICE + STEP, HUNDRED, "G"));
    long low = postOf(token, "Low", line(RAW, RAW_PRICE, HUNDRED, "G"));

    assertIds(read(get(STORE_PATH, sellerId).param(PARAM_SORT, PRICE_ASC)).get("listings"),
        low, high, empty);
    assertIds(read(get(STORE_PATH, sellerId).param(PARAM_SORT, PRICE_DESC)).get("listings"),
        high, low, empty);
    assertIds(read(get(STORE_PATH, sellerId)).get("listings"), low, high, empty);
  }

  @Test
  void storeUnknownSortIsRejected() throws Exception {
    long sellerId = products.userId(stockedSeller());

    mockMvc.perform(get(STORE_PATH, sellerId).param(PARAM_SORT, "CHEAPEST"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(CODE_CHECK).value("COM-001"));
  }

  /** Returns a word that no other post holds. */
  private static String word() {
    return "w" + UUID.randomUUID().toString().replace("-", "");
  }

  private JsonNode read(MockHttpServletRequestBuilder request) throws Exception {
    return support.readJson(
        mockMvc.perform(request).andExpect(status().isOk()).andReturn());
  }

  private JsonNode search(String text) throws Exception {
    return read(get(LIST_PATH).param(PARAM_Q, text));
  }

  private JsonNode search(String text, String sort) throws Exception {
    return read(get(LIST_PATH).param(PARAM_Q, text).param(PARAM_SORT, sort));
  }

  /** Checks the total and the order of the posts of one page. */
  private static void assertIds(JsonNode page, long... ids) {
    List<Long> found = new ArrayList<>();
    page.get("items").forEach(item -> found.add(item.get("id").asLong()));
    assertEquals(Arrays.stream(ids).boxed().collect(Collectors.toList()), found);
    assertEquals(ids.length, page.get("totalElements").asInt());
  }

  private void saveRequest(long sellerId, String name, SellerRequestStatus status) {
    SellerRequest request = new SellerRequest();
    request.setUserId(sellerId);
    request.setBusinessName(name);
    request.setNote("");
    request.setStatus(status);
    request.setCreatedAt(Instant.now());
    sellerRequests.save(request);
  }

  /** Makes a post and switches it off. */
  private long offPostOf(String token) throws Exception {
    long postId = postOf(token, "Off post", line(RAW, RAW_PRICE, HUNDRED, "G"));
    listings.setActive(token, postId, false).andExpect(status().isOk());
    return postId;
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

  @Test
  void listDetailAndStoreShowPhotosInOrder() throws Exception {
    String token = stockedSeller();
    long sellerId = products.userId(token);
    String first = photoLink(sellerId);
    String second = photoLink(sellerId);
    long postId = photoPost(token, second, first);
    String inList = "$.items[?(@.id == " + postId + ")].images[";

    mockMvc.perform(get(DETAIL_PATH, postId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.images", contains(second, first)));
    mockMvc.perform(get(LIST_PATH).param("size", ALL_ON_ONE_PAGE))
        .andExpect(status().isOk())
        .andExpect(jsonPath(inList + "0]", contains(second)))
        .andExpect(jsonPath(inList + "1]", contains(first)));
    mockMvc.perform(get(STORE_PATH, sellerId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.listings.items[0].images", contains(second, first)));
  }

  @Test
  void photosOfPageNeedFixedNumberOfQueries() throws Exception {
    String token = stockedSeller();
    long sellerId = products.userId(token);
    for (int i = 0; i < PHOTO_POSTS; i++) {
      photoPost(token, photoLink(sellerId), photoLink(sellerId));
    }
    Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    statistics.setStatisticsEnabled(true);
    try {
      // Both pages are full, so both run the count query.
      long two = queriesOfStorePage(statistics, sellerId, TWO_ITEMS);
      long three = queriesOfStorePage(statistics, sellerId, PHOTO_POSTS);

      assertTrue(two > 0);
      assertEquals(two, three);
    } finally {
      statistics.setStatisticsEnabled(false);
    }
  }

  private long queriesOfStorePage(Statistics statistics, long sellerId, int size)
      throws Exception {
    statistics.clear();
    mockMvc.perform(get(STORE_PATH, sellerId).param("size", String.valueOf(size)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.listings.items", hasSize(size)))
        .andExpect(jsonPath("$.listings.items[" + (size - 1) + "].images", hasSize(TWO_ITEMS)));
    return statistics.getPrepareStatementCount();
  }

  private long photoPost(String token, String... links) throws Exception {
    return listings.idOf(listings.create(token,
        withImages(postBody("Photos", line(RAW, RAW_PRICE, HUNDRED, "G")), links))
        .andExpect(status().isCreated()));
  }

  @Test
  void filtersByTag() throws Exception {
    String admin = products.adminToken();
    String code = listings.newTag(admin, false);
    String token = stockedSeller();
    long tagged = taggedPost(token, "Tagged", code);
    taggedPost(token, "Other", "GIFT");

    JsonNode page = read(get(LIST_PATH).param(PARAM_TAG, code));

    assertIds(page, tagged);
    assertEquals(code, page.get("items").get(0).get("tags").get(0).get("code").asText());
  }

  @Test
  void unknownTagFilterIsNotFound() throws Exception {
    mockMvc.perform(get(LIST_PATH).param(PARAM_TAG, "NOPE"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath(CODE_CHECK).value("TAG-001"));
    String longCode = String.join("", Collections.nCopies(ValidationLimits.TAG_CODE_MAX + 1, "A"));
    mockMvc.perform(get(LIST_PATH).param(PARAM_TAG, longCode))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath(CODE_CHECK).value("TAG-001"));
  }

  @Test
  void tagFilterWithNulCharacterIsNotFound() throws Exception {
    // Inside the code: Spring trims each item of a list parameter, also a NUL at an end.
    for (String[] codes : new String[][] {{"GI\u0000FT"}, {"GIFT", "GI\u0000FT"}}) {
      mockMvc.perform(get(LIST_PATH).param(PARAM_TAG, codes))
          .andExpect(status().isNotFound())
          .andExpect(jsonPath(CODE_CHECK).value("TAG-001"));
    }
  }

  @Test
  void switchedOffTagFilterIsEmpty() throws Exception {
    String admin = products.adminToken();
    String code = listings.newTag(admin, false);
    long postId = taggedPost(stockedSeller(), "Off tag", code);
    listings.switchTag(admin, code, false);

    assertIds(read(get(LIST_PATH).param(PARAM_TAG, code)));
    mockMvc.perform(get(DETAIL_PATH, postId))
        .andExpect(jsonPath("$.tags", hasSize(0)));
    listings.switchTag(admin, code, true);
    assertIds(read(get(LIST_PATH).param(PARAM_TAG, code)), postId);
  }

  @Test
  void endedTagDoesNotCount() throws Exception {
    String admin = products.adminToken();
    String code = listings.newTag(admin, true);
    long postId = postOf(stockedSeller(), "Ending", line(RAW, RAW_PRICE, HUNDRED, "G"));
    Instant end = clock.instant().plus(SOON);
    listings.promote(admin, postId, promotionBody(0, null, specialTag(code, end)))
        .andExpect(status().isOk());
    assertIds(read(get(LIST_PATH).param(PARAM_TAG, code)), postId);

    clock.advance(LATER);

    assertIds(read(get(LIST_PATH).param(PARAM_TAG, code)));
    mockMvc.perform(get(DETAIL_PATH, postId))
        .andExpect(jsonPath("$.tags", hasSize(0)));
  }

  @Test
  void sortsByPriorityThenNewest() throws Exception {
    String admin = products.adminToken();
    String word = word();
    String token = stockedSeller();
    long low = postOf(token, word, line(RAW, RAW_PRICE, HUNDRED, "G"));
    long older = postOf(token, word, line(RAW, RAW_PRICE, HUNDRED, "G"));
    long high = postOf(token, word, line(RAW, PRICE_2, HUNDRED, "G"));
    long newer = postOf(token, word, line(RAW, PRICE_3, HUNDRED, "G"));
    prioritize(admin, low, LOW);
    prioritize(admin, high, HIGH);

    assertIds(search(word, PRIORITY), high, low, newer, older);
  }

  @Test
  void prioritySortPutsOutOfStockLast() throws Exception {
    String admin = products.adminToken();
    String word = word();
    String token = stockedSeller();
    long empty = postOf(token, word, line(RAW, RAW_PRICE, "0", "G"));
    long plain = postOf(token, word, line(RAW, RAW_PRICE, HUNDRED, "G"));
    prioritize(admin, empty, HIGH);

    assertIds(search(word, PRIORITY), plain, empty);
  }

  @Test
  void endedPriorityCountsAsZero() throws Exception {
    String admin = products.adminToken();
    String word = word();
    String token = stockedSeller();
    long ending = postOf(token, word, line(RAW, RAW_PRICE, HUNDRED, "G"));
    long newer = postOf(token, word, line(RAW, RAW_PRICE, HUNDRED, "G"));
    listings.promote(admin, ending, promotionBody(HIGH, clock.instant().plus(SOON)))
        .andExpect(status().isOk());
    assertIds(search(word, PRIORITY), ending, newer);

    clock.advance(LATER);

    assertIds(search(word, PRIORITY), newer, ending);
  }

  @Test
  void tagFilterWorksWithSearchTypeProvinceAndPages() throws Exception {
    String admin = products.adminToken();
    String code = listings.newTag(admin, false);
    String word = word();
    String token = stockedSeller();
    long older = taggedPost(token, word, code);
    final long newer = taggedPost(token, word, code);
    taggedPost(token, "Unrelated", code);
    postOf(token, word, line(RAW, RAW_PRICE, HUNDRED, "G"));
    prioritize(admin, older, HIGH);

    MockHttpServletRequestBuilder request = get(LIST_PATH).param(PARAM_Q, word)
        .param(PARAM_TAG, code).param("productCode", RAW).param(PARAM_PROVINCE, PROVINCE_HANOI)
        .param(PARAM_SORT, PRIORITY).param("size", ONE).param("page", ONE);
    JsonNode page = read(request);

    assertEquals(TWO_ITEMS, page.get("totalElements").asInt());
    assertEquals(newer, page.get("items").get(0).get("id").asLong());
    assertIds(read(get(LIST_PATH).param(PARAM_Q, word).param(PARAM_TAG, code)
        .param("productCode", CLEANED)));
  }

  @Test
  void storeRefusesPrioritySort() throws Exception {
    long sellerId = products.userId(stockedSeller());

    mockMvc.perform(get(STORE_PATH, sellerId).param(PARAM_SORT, PRIORITY))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(CODE_CHECK).value("COM-001"));
  }

  @Test
  void listDetailAndStoreShowTags() throws Exception {
    String admin = products.adminToken();
    String token = stockedSeller();
    final String special = listings.newTag(admin, true);
    long sellerId = products.userId(token);
    long postId = taggedPost(token, "All tags", "WHOLESALE", "GIFT");
    listings.promote(admin, postId, promotionBody(HIGH, null, specialTag(special, null)))
        .andExpect(status().isOk());

    mockMvc.perform(get(DETAIL_PATH, postId))
        .andExpect(jsonPath("$.tags[*].code", containsInAnyOrder(special, "GIFT", "WHOLESALE")))
        .andExpect(jsonPath("$.priority").doesNotExist());
    mockMvc.perform(get(STORE_PATH, sellerId))
        .andExpect(jsonPath("$.listings.items[0].tags[*].code",
            containsInAnyOrder(special, "GIFT", "WHOLESALE")))
        .andExpect(jsonPath("$.listings.items[0].priority").doesNotExist());
    mockMvc.perform(get(LIST_PATH).param("size", ONE))
        .andExpect(jsonPath("$.items[0].tags[*].code",
            containsInAnyOrder(special, "GIFT", "WHOLESALE")));
  }

  @Test
  void commonTagsWithMorePostsComeFirst() throws Exception {
    String admin = products.adminToken();
    String token = stockedSeller();
    final String special = listings.newTag(admin, true);
    final String first = listings.newTag(admin, false);
    final String second = listings.newTag(admin, false);
    final String rare = first.compareTo(second) < 0 ? first : second;
    final String popular = rare.equals(first) ? second : first;
    long postId = taggedPost(token, "Ranked", rare, popular);
    listings.promote(admin, postId, promotionBody(HIGH, null, specialTag(special, null)))
        .andExpect(status().isOk());
    // The same use: the order is by code.
    assertTagOrder(token, postId, special, rare, popular);

    long other = taggedPost(token, "Other", popular);
    assertTagOrder(token, postId, special, popular, rare);

    // A switched-off post does not count.
    listings.setActive(token, other, false).andExpect(status().isOk());
    assertTagOrder(token, postId, special, rare, popular);
  }

  /** Detail, public list, store, own list, and the tag list have the same order. */
  private void assertTagOrder(String token, long postId, String... codes) throws Exception {
    long sellerId = products.userId(token);
    String ofPost = "[?(@.id==" + postId + ")].tags[*].code";
    mockMvc.perform(get(DETAIL_PATH, postId))
        .andExpect(jsonPath("$.tags[*].code", contains(codes)));
    mockMvc.perform(get(LIST_PATH).param(PARAM_TAG, codes[0]))
        .andExpect(jsonPath("$.items" + ofPost, contains(codes)));
    mockMvc.perform(get(STORE_PATH, sellerId))
        .andExpect(jsonPath("$.listings.items" + ofPost, contains(codes)));
    listings.listOwn(token).andExpect(jsonPath("$.items" + ofPost, contains(codes)));
    String wanted = String.join("' || @.code=='", codes);
    mockMvc.perform(get("/api/tags"))
        .andExpect(jsonPath("$[?(@.code=='" + wanted + "')].code", contains(codes)));
  }

  @Test
  void defaultOrderIgnoresPriority() throws Exception {
    String admin = products.adminToken();
    String word = word();
    String token = stockedSeller();
    long older = postOf(token, word, line(RAW, RAW_PRICE, HUNDRED, "G"));
    long newer = postOf(token, word, line(RAW, RAW_PRICE, "0", "G"));
    prioritize(admin, older, HIGH);

    assertIds(search(word), newer, older);
    assertIds(search(word, "NEWEST"), newer, older);
  }

  @Test
  void tagsOfPageNeedFixedNumberOfQueries() throws Exception {
    String admin = products.adminToken();
    String token = stockedSeller();
    long sellerId = products.userId(token);
    for (int i = 0; i < PHOTO_POSTS; i++) {
      taggedPost(token, "Tags", listings.newTag(admin, false), "GIFT");
    }
    Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    statistics.setStatisticsEnabled(true);
    try {
      long two = queriesOfTaggedPage(statistics, sellerId, TWO_ITEMS);
      long three = queriesOfTaggedPage(statistics, sellerId, PHOTO_POSTS);

      assertTrue(two > 0);
      assertEquals(two, three);
    } finally {
      statistics.setStatisticsEnabled(false);
    }
  }

  private long queriesOfTaggedPage(Statistics statistics, long sellerId, int size)
      throws Exception {
    statistics.clear();
    mockMvc.perform(get(STORE_PATH, sellerId).param("size", String.valueOf(size)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.listings.items", hasSize(size)))
        .andExpect(jsonPath("$.listings.items[" + (size - 1) + "].tags", hasSize(TWO_ITEMS)));
    return statistics.getPrepareStatementCount();
  }

  @Test
  void postsWithMoreOfTheTagsComeFirst() throws Exception {
    String admin = products.adminToken();
    String first = listings.newTag(admin, false);
    String second = listings.newTag(admin, false);
    String token = stockedSeller();
    long both = taggedPost(token, "b both", first, second);
    long one = taggedPost(token, "a one", second);
    taggedPost(token, "a none", "GIFT");

    JsonNode page = read(get(LIST_PATH).param(PARAM_TAG, first, second));

    assertEquals(TWO_ITEMS, page.get("totalElements").asInt());
    assertIds(page, both, one);
  }

  @Test
  void filtersBySeveralTags() throws Exception {
    String admin = products.adminToken();
    String first = listings.newTag(admin, false);
    String second = listings.newTag(admin, false);
    String token = stockedSeller();
    long one = taggedPost(token, "a", first);
    long two = taggedPost(token, "b", second);
    taggedPost(token, "c", "GIFT");

    assertIds(read(get(LIST_PATH).param(PARAM_TAG, first, second)), one, two);
    assertIds(read(get(LIST_PATH).param(PARAM_TAG, first + "," + second)), one, two);
  }

  @Test
  void severalTagsWithoutSortOrderByTitle() throws Exception {
    String admin = products.adminToken();
    String first = listings.newTag(admin, false);
    String second = listings.newTag(admin, false);
    String token = stockedSeller();
    long dao = taggedPost(token, "Đào", first);
    long cam = taggedPost(token, "cam", second);
    long an = taggedPost(token, "Ăn", first);
    long en = taggedPost(token, "Én", second);
    long buoi = taggedPost(token, "Bưởi", first);
    // The same title without accents and case: the higher ID comes first.
    long camAgain = taggedPost(token, "CẢM", first);

    assertIds(read(get(LIST_PATH).param(PARAM_TAG, first, second)),
        an, buoi, camAgain, cam, dao, en);
  }

  @Test
  void severalTagsKeepTheRequestedSort() throws Exception {
    String admin = products.adminToken();
    String first = listings.newTag(admin, false);
    String second = listings.newTag(admin, false);
    String token = stockedSeller();
    long emptyBoth = listings.idOf(listings.create(token, withTags(
        postBody("a", line(RAW, RAW_PRICE, "0", "G")), first, second))
        .andExpect(status().isCreated()));
    long dearBoth = listings.idOf(listings.create(token, withTags(
        postBody("b", line(RAW, PRICE_3, HUNDRED, "G")), first, second))
        .andExpect(status().isCreated()));
    long cheapOne = taggedPost(token, "c", first);
    long dearOne = listings.idOf(listings.create(token, withTags(
        postBody("d", line(RAW, PRICE_2, HUNDRED, "G")), second))
        .andExpect(status().isCreated()));
    prioritize(admin, dearOne, HIGH);

    assertIds(read(get(LIST_PATH).param(PARAM_TAG, first, second).param(PARAM_SORT, PRICE_ASC)),
        dearBoth, emptyBoth, cheapOne, dearOne);
    assertIds(read(get(LIST_PATH).param(PARAM_TAG, first, second).param(PARAM_SORT, PRICE_DESC)),
        dearBoth, emptyBoth, dearOne, cheapOne);
    assertIds(read(get(LIST_PATH).param(PARAM_TAG, first, second).param(PARAM_SORT, PRIORITY)),
        dearBoth, emptyBoth, dearOne, cheapOne);
  }

  @Test
  void severalTagsWithNewestSort() throws Exception {
    String admin = products.adminToken();
    String first = listings.newTag(admin, false);
    String second = listings.newTag(admin, false);
    String token = stockedSeller();
    long both = taggedPost(token, "c", first, second);
    long older = taggedPost(token, "a", first);
    long newer = taggedPost(token, "b", second);

    assertIds(read(get(LIST_PATH).param(PARAM_TAG, first, second).param(PARAM_SORT, "NEWEST")),
        both, newer, older);
  }

  @Test
  void repeatedTagCodeCountsOnce() throws Exception {
    String admin = products.adminToken();
    String code = listings.newTag(admin, false);
    String token = stockedSeller();
    long older = taggedPost(token, "a", code);
    long newer = taggedPost(token, "b", code);

    // One tag: newest first, not the title order of several tags.
    assertIds(read(get(LIST_PATH).param(PARAM_TAG, code, code)), newer, older);
  }

  @Test
  void unknownTagAmongSeveralIsNotFound() throws Exception {
    mockMvc.perform(get(LIST_PATH).param(PARAM_TAG, "GIFT", "NOPE"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath(CODE_CHECK).value("TAG-001"));
  }

  @Test
  void emptyTagCodeIsNoCondition() throws Exception {
    String word = word();
    long postId = postOf(stockedSeller(), word, line(RAW, RAW_PRICE, HUNDRED, "G"));

    assertIds(read(get(LIST_PATH).param(PARAM_Q, word).param(PARAM_TAG, "")), postId);
  }

  @Test
  void tagOutsidePeriodDoesNotCount() throws Exception {
    String admin = products.adminToken();
    String code = listings.newTag(admin, false);
    long postId = taggedPost(stockedSeller(), "Holiday", code);
    Instant start = clock.instant().plus(SOON);
    listings.setTagPeriod(admin, code, start, start.plus(SOON));

    assertIds(read(get(LIST_PATH).param(PARAM_TAG, code)));
    mockMvc.perform(get(DETAIL_PATH, postId)).andExpect(jsonPath("$.tags", hasSize(0)));
    clock.advance(SOON);
    assertIds(read(get(LIST_PATH).param(PARAM_TAG, code)), postId);
    mockMvc.perform(get(DETAIL_PATH, postId)).andExpect(jsonPath("$.tags", hasSize(1)));
    clock.advance(LATER);
    assertIds(read(get(LIST_PATH).param(PARAM_TAG, code)));
    mockMvc.perform(get(DETAIL_PATH, postId)).andExpect(jsonPath("$.tags", hasSize(0)));
  }

  @Test
  void tagNotOpenDoesNotRaiseThePost() throws Exception {
    String admin = products.adminToken();
    String first = listings.newTag(admin, false);
    String off = listings.newTag(admin, false);
    String later = listings.newTag(admin, false);
    String token = stockedSeller();
    long many = taggedPost(token, "b", first, off, later);
    long one = taggedPost(token, "a", first);
    listings.switchTag(admin, off, false);
    listings.setTagPeriod(admin, later, clock.instant().plus(SOON), null);

    assertIds(read(get(LIST_PATH).param(PARAM_TAG, first, off, later)), one, many);
  }

  @Test
  void severalTagsWorkWithSearchTypeProvinceAndPages() throws Exception {
    String admin = products.adminToken();
    String first = listings.newTag(admin, false);
    String second = listings.newTag(admin, false);
    String word = word();
    String token = stockedSeller();
    final long one = taggedPost(token, word + " a", first);
    final long both = taggedPost(token, word + " c", first, second);
    final long other = taggedPost(token, word + " b", second);
    taggedPost(token, "Unrelated", first, second);
    postOf(token, word, line(RAW, RAW_PRICE, HUNDRED, "G"));

    List<Long> seen = new ArrayList<>();
    for (int page = 0; page < PHOTO_POSTS; page++) {
      JsonNode found = read(get(LIST_PATH).param(PARAM_Q, word).param(PARAM_TAG, first, second)
          .param("productCode", RAW).param(PARAM_PROVINCE, PROVINCE_HANOI)
          .param("size", ONE).param("page", String.valueOf(page)));
      assertEquals(PHOTO_POSTS, found.get("totalElements").asInt());
      seen.add(found.get("items").get(0).get("id").asLong());
    }

    assertEquals(Arrays.asList(both, one, other), seen);
  }

  private long taggedPost(String token, String title, String... codes) throws Exception {
    return listings.idOf(listings.create(token,
        withTags(postBody(title, line(RAW, RAW_PRICE, HUNDRED, "G")), codes))
        .andExpect(status().isCreated()));
  }

  private void prioritize(String admin, long postId, int priority) throws Exception {
    listings.promote(admin, postId, promotionBody(priority, null)).andExpect(status().isOk());
  }
}
