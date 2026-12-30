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
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.listing.ListingTestSupport;
import com.birdnest.market.listing.config.CloudinaryProperties;
import com.birdnest.market.product.ProductTestSupport;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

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
  private static final String IMAGES = "$.images";
  private static final int MANY = 1000;
  /** The rules on the photo list as a whole: its length, and no repeated item. */
  private static final int LIST_RULES = 2;

  private static final String TAG_CODES = "$.tags[*].code";
  private static final int VERY_MANY = 100_000;
  private static final int PRIORITY = 7;
  private static final Duration FAST = Duration.ofSeconds(5);

  private final MockMvc mockMvc;
  private final ListingTestSupport listings;
  private final ProductTestSupport products;
  private final CloudinaryProperties cloudinary;

  @Autowired
  SellerListingApiTest(MockMvc mockMvc, ListingTestSupport listings,
      ProductTestSupport products, CloudinaryProperties cloudinary) {
    this.cloudinary = cloudinary;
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

  @Test
  void createWithPhotosReturnsThemInOrder() throws Exception {
    String token = stockedWithBothTypes();
    long sellerId = products.userId(token);
    String first = photoLink(sellerId);
    String second = photoLink(sellerId);

    listings.create(token, withImages(photoPost(), second, first))
        .andExpect(status().isCreated())
        .andExpect(jsonPath(IMAGES, contains(second, first)));
  }

  @Test
  void createWithoutPhotosHasEmptyImages() throws Exception {
    String token = stockedWithBothTypes();

    listings.create(token, photoPost())
        .andExpect(status().isCreated())
        .andExpect(jsonPath(IMAGES, hasSize(0)));
  }

  @Test
  void sixPhotosAreRejected() throws Exception {
    String token = stockedWithBothTypes();
    long sellerId = products.userId(token);
    String[] links = new String[ValidationLimits.LISTING_PHOTOS_MAX + 1];
    for (int i = 0; i < links.length; i++) {
      links[i] = photoLink(sellerId);
    }

    assertInvalid(listings.create(token, withImages(photoPost(), links)));
    listings.create(token,
            withImages(photoPost(), Arrays.copyOf(links, ValidationLimits.LISTING_PHOTOS_MAX)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath(IMAGES, hasSize(ValidationLimits.LISTING_PHOTOS_MAX)));
  }

  @Test
  void nullPhotoIsRejected() throws Exception {
    String token = stockedWithBothTypes();
    String body = photoPost();

    listings.create(token, body.substring(0, body.length() - 1) + ",\"images\":[null]}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("LST-006"));
  }

  @Test
  void longListOfNullPhotosGivesOneError() throws Exception {
    String token = stockedWithBothTypes();
    String body = photoPost();
    String nulls = String.join(",", Collections.nCopies(MANY, "null"));

    listings.create(token, body.substring(0, body.length() - 1) + ",\"images\":[" + nulls + "]}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"))
        // One for the length and one for the repeated items, not one for each item.
        .andExpect(jsonPath("$.details", hasSize(LIST_RULES)));
  }

  @Test
  void tooLongPhotoLinkIsRejected() throws Exception {
    String token = stockedWithBothTypes();
    // The column holds 500 characters.
    String link = photoLink(products.userId(token))
        .replaceFirst("/v[0-9]+/", "/v" + String.join("", Collections.nCopies(MANY, "1")) + "/");

    listings.create(token, withImages(photoPost(), link))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("LST-006"));
  }

  @Test
  void repeatedPhotoIsRejected() throws Exception {
    String token = stockedWithBothTypes();
    String link = photoLink(products.userId(token));

    assertInvalid(listings.create(token, withImages(photoPost(), link, link)));
  }

  @Test
  void ownListAndSwitchShowPhotosInOrder() throws Exception {
    String token = stockedWithBothTypes();
    long sellerId = products.userId(token);
    String first = photoLink(sellerId);
    String second = photoLink(sellerId);
    long id = listings.idOf(listings.create(token, withImages(photoPost(), second, first)));

    listings.listOwn(token)
        .andExpect(jsonPath("$.items[0].images", contains(second, first)));
    listings.setActive(token, id, false)
        .andExpect(status().isOk())
        .andExpect(jsonPath(IMAGES, contains(second, first)));
  }

  @Test
  void photoOfAnotherSellerIsRejected() throws Exception {
    String token = stockedWithBothTypes();
    long other = products.userId(listings.sellerWithLocation());

    listings.create(token, withImages(photoPost(), photoLink(other)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("LST-006"));
    listings.listOwn(token).andExpect(jsonPath("$.items", hasSize(0)));
  }

  @Test
  void rejectedEditKeepsTheOldPhotos() throws Exception {
    String token = stockedWithBothTypes();
    long sellerId = products.userId(token);
    String old = photoLink(sellerId);
    long id = listings.idOf(listings.create(token, withImages(photoPost(), old)));

    listings.update(token, id,
            withImages(photoPost(), photoLink(sellerId), photoLink(sellerId + 1)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("LST-006"));
    listings.listOwn(token).andExpect(jsonPath("$.items[0].images", contains(old)));
  }

  @Test
  void editWithoutImagesKeepsPhotos() throws Exception {
    String token = stockedWithBothTypes();
    String link = photoLink(products.userId(token));
    long id = listings.idOf(listings.create(token, withImages(photoPost(), link)));

    listings.update(token, id, photoPost())
        .andExpect(status().isOk())
        .andExpect(jsonPath(IMAGES, contains(link)));
    listings.listOwn(token).andExpect(jsonPath("$.items[0].images", contains(link)));
  }

  @Test
  void editWithEmptyImagesRemovesPhotos() throws Exception {
    String token = stockedWithBothTypes();
    String link = photoLink(products.userId(token));
    long id = listings.idOf(listings.create(token, withImages(photoPost(), link)));

    listings.update(token, id, withImages(photoPost()))
        .andExpect(status().isOk())
        .andExpect(jsonPath(IMAGES, hasSize(0)));
    listings.listOwn(token).andExpect(jsonPath("$.items[0].images", hasSize(0)));
  }

  @Test
  void photoAlreadyOnThePostIsKeptAfterCloudChange() throws Exception {
    String token = stockedWithBothTypes();
    long sellerId = products.userId(token);
    String link = photoLink(sellerId);
    long id = listings.idOf(listings.create(token, withImages(photoPost(), link)));
    String cloudName = cloudinary.getCloudName();
    cloudinary.setCloudName("other-cloud");
    try {
      listings.update(token, id, withImages(photoPost(), link))
          .andExpect(status().isOk())
          .andExpect(jsonPath(IMAGES, contains(link)));
      listings.update(token, id, withImages(photoPost(), link, photoLink(sellerId)))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("LST-006"));
    } finally {
      cloudinary.setCloudName(cloudName);
    }
  }

  private static String photoPost() {
    return postBody("Photos", line(RAW, RAW_MIN_PRICE, "100", "G"));
  }

  private static void assertInvalid(ResultActions result) throws Exception {
    result.andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
  }

  @Test
  void createWithTags() throws Exception {
    String token = stockedWithBothTypes();

    listings.create(token, withTags(photoPost(), "WHOLESALE", "GIFT"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath(TAG_CODES, containsInAnyOrder("GIFT", "WHOLESALE")))
        .andExpect(jsonPath("$.tags[?(@.code=='GIFT')].nameEn", contains("Gift")))
        .andExpect(jsonPath("$.tags[?(@.code=='GIFT')].special", contains(false)));
  }

  @Test
  void updateReplacesCommonTags() throws Exception {
    String token = stockedWithBothTypes();
    long id = listings.idOf(listings.create(token, withTags(photoPost(), "GIFT")));

    listings.update(token, id, withTags(photoPost(), "WHOLESALE"))
        .andExpect(status().isOk())
        .andExpect(jsonPath(TAG_CODES, contains("WHOLESALE")));
    listings.listOwn(token)
        .andExpect(jsonPath("$.items[0].tags[*].code", contains("WHOLESALE")));
  }

  @Test
  void updateWithoutTagsKeepsTags() throws Exception {
    String token = stockedWithBothTypes();
    long id = listings.idOf(listings.create(token, withTags(photoPost(), "GIFT")));

    listings.update(token, id, photoPost())
        .andExpect(status().isOk())
        .andExpect(jsonPath(TAG_CODES, contains("GIFT")));
  }

  @Test
  void emptyTagsRemoveCommonTags() throws Exception {
    String token = stockedWithBothTypes();
    long id = listings.idOf(listings.create(token, withTags(photoPost(), "GIFT")));

    listings.update(token, id, withTags(photoPost()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.tags", hasSize(0)));
    listings.listOwn(token).andExpect(jsonPath("$.items[0].tags", hasSize(0)));
  }

  @Test
  void updateWithSameTagWorks() throws Exception {
    String token = stockedWithBothTypes();
    long id = listings.idOf(listings.create(token, withTags(photoPost(), "GIFT")));

    listings.update(token, id, withTags(photoPost(), "GIFT", "WHOLESALE"))
        .andExpect(status().isOk())
        .andExpect(jsonPath(TAG_CODES, containsInAnyOrder("GIFT", "WHOLESALE")));
  }

  @Test
  void specialTagIsRefused() throws Exception {
    String token = stockedWithBothTypes();

    listings.create(token, withTags(photoPost(), "GIFT", "FEATURED"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("TAG-002"));
    listings.listOwn(token).andExpect(jsonPath("$.items", hasSize(0)));
  }

  @Test
  void unknownTagIsNotFound() throws Exception {
    String token = stockedWithBothTypes();
    long id = listings.idOf(listings.create(token, withTags(photoPost(), "GIFT")));

    assertTagNotFound(listings.create(token, withTags(photoPost(), "NOPE")));
    assertTagNotFound(listings.update(token, id, withTags(photoPost(), "gift")));
    listings.listOwn(token)
        .andExpect(jsonPath("$.items", hasSize(1)))
        .andExpect(jsonPath("$.items[0].tags[*].code", contains("GIFT")));
  }

  @Test
  void switchedOffTagIsNotFound() throws Exception {
    String token = stockedWithBothTypes();
    String admin = products.adminToken();
    String code = listings.newTag(admin, false);
    listings.switchTag(admin, code, false);

    assertTagNotFound(listings.create(token, withTags(photoPost(), code)));
  }

  @Test
  void tooManyTagsAreRejected() throws Exception {
    String token = stockedWithBothTypes();

    assertInvalid(listings.create(token,
        withTags(photoPost(), "A", "B", "C", "D")));
  }

  @Test
  void threeTagsAreAccepted() throws Exception {
    String token = stockedWithBothTypes();
    String code = listings.newTag(products.adminToken(), false);

    listings.create(token, withTags(photoPost(), "GIFT", "WHOLESALE", code))
        .andExpect(status().isCreated())
        .andExpect(jsonPath(TAG_CODES, containsInAnyOrder("GIFT", "WHOLESALE", code)));
  }

  @Test
  void repeatedTagIsRejected() throws Exception {
    String token = stockedWithBothTypes();

    assertInvalid(listings.create(token, withTags(photoPost(), "GIFT", "GIFT")));
  }

  @Test
  void nullTagIsNotFound() throws Exception {
    String token = stockedWithBothTypes();
    String body = photoPost();

    assertTagNotFound(listings.create(token,
        body.substring(0, body.length() - 1) + ",\"tags\":[null]}"));
  }

  @Test
  void tagWithNulCharacterIsNotFound() throws Exception {
    String token = stockedWithBothTypes();

    assertTagNotFound(listings.create(token, withTags(photoPost(), "GIFT\\u0000")));
  }

  @Test
  void veryLongTagListIsRejectedFast() throws Exception {
    String token = stockedWithBothTypes();
    String body = photoPost();
    String nulls = String.join(",", Collections.nCopies(VERY_MANY, "null"));

    assertTimeout(FAST, () -> {
      assertInvalid(listings.create(token,
          body.substring(0, body.length() - 1) + ",\"tags\":[" + nulls + "]}"));
    });
  }

  @Test
  void updateKeepsSpecialTagsAndPriority() throws Exception {
    String token = stockedWithBothTypes();
    String admin = products.adminToken();
    long id = listings.idOf(listings.create(token, withTags(photoPost(), "GIFT")));
    listings.promote(admin, id, promotionBody(PRIORITY, null, specialTag("FEATURED", null)))
        .andExpect(status().isOk());
    String body = withTags(photoPost(), "WHOLESALE");

    listings.update(token, id, body)
        .andExpect(status().isOk())
        .andExpect(jsonPath(TAG_CODES, contains("FEATURED", "WHOLESALE")));
    listings.promotion(admin, id)
        .andExpect(jsonPath("$.priority").value(PRIORITY))
        .andExpect(jsonPath("$.specialTags[*].code", contains("FEATURED")));
  }

  @Test
  void updateKeepsSwitchedOffTags() throws Exception {
    String token = stockedWithBothTypes();
    String admin = products.adminToken();
    String code = listings.newTag(admin, false);
    long id = listings.idOf(listings.create(token, withTags(photoPost(), code)));
    listings.switchTag(admin, code, false);

    listings.update(token, id, withTags(photoPost(), "GIFT"))
        .andExpect(status().isOk())
        .andExpect(jsonPath(TAG_CODES, contains("GIFT")));
    listings.switchTag(admin, code, true);
    listings.listOwn(token)
        .andExpect(jsonPath("$.items[0].tags[*].code", containsInAnyOrder("GIFT", code)));
  }

  @Test
  void ownListShowsTags() throws Exception {
    String token = stockedWithBothTypes();
    listings.create(token, withTags(photoPost(), "GIFT")).andExpect(status().isCreated());
    listings.create(token, photoPost()).andExpect(status().isCreated());

    listings.listOwn(token)
        .andExpect(jsonPath("$.items[0].tags", hasSize(0)))
        .andExpect(jsonPath("$.items[1].tags[*].code", contains("GIFT")));
  }

  @Test
  void priorityIsRefused() throws Exception {
    assertPromotionRefused("\"priority\":99");
    assertPromotionRefused("\"priority\":0");
  }

  @Test
  void priorityEndIsRefused() throws Exception {
    assertPromotionRefused("\"priorityEndsAt\":\"2027-01-31T17:00:00Z\"");
  }

  @Test
  void specialTagsFieldIsRefused() throws Exception {
    assertPromotionRefused("\"specialTags\":[{\"code\":\"FEATURED\"}]");
    assertPromotionRefused("\"specialTags\":[]");
  }

  @Test
  void nullPriorityIsAccepted() throws Exception {
    String token = stockedWithBothTypes();
    String body = withField(photoPost(),
        "\"priority\":null,\"priorityEndsAt\":null,\"specialTags\":null");

    long id = listings.idOf(listings.create(token, body).andExpect(status().isCreated()));
    listings.update(token, id, body).andExpect(status().isOk());
  }

  @Test
  void tagOutsidePeriodIsNotFound() throws Exception {
    String token = stockedWithBothTypes();
    String admin = products.adminToken();
    String code = listings.newTag(admin, false);
    listings.setTagPeriod(admin, code, Instant.now().plus(Duration.ofDays(1)), null);

    assertTagNotFound(listings.create(token, withTags(photoPost(), code)));
  }

  @Test
  void updateKeepsTagOutsidePeriod() throws Exception {
    String token = stockedWithBothTypes();
    String admin = products.adminToken();
    String code = listings.newTag(admin, false);
    long id = listings.idOf(listings.create(token, withTags(photoPost(), code)));
    listings.setTagPeriod(admin, code, Instant.now().plus(Duration.ofDays(1)), null);

    listings.update(token, id, withTags(photoPost()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.tags", hasSize(0)));
    listings.setTagPeriod(admin, code, null, null);
    listings.listOwn(token)
        .andExpect(jsonPath("$.items[0].tags[*].code", contains(code)));
  }

  /** Create and edit give LST-008 and change nothing. */
  private void assertPromotionRefused(String field) throws Exception {
    String token = stockedWithBothTypes();
    long id = listings.idOf(listings.create(token, photoPost()));
    String body = withField(postBody("Changed", line(RAW, RAW_MIN_PRICE, "100", "G")), field);

    for (ResultActions result : Arrays.asList(listings.create(token, body),
        listings.update(token, id, body))) {
      result.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("LST-008"));
    }
    listings.listOwn(token)
        .andExpect(jsonPath("$.items", hasSize(1)))
        .andExpect(jsonPath("$.items[0].title").value("Photos"));
    // The rules of the body come first.
    assertInvalid(listings.create(token, withField(postBody("", line(RAW, RAW_MIN_PRICE, "100",
        "G")), field)));
  }

  private static String withField(String body, String field) {
    return body.substring(0, body.length() - 1) + "," + field + "}";
  }

  private static void assertTagNotFound(ResultActions result) throws Exception {
    result.andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("TAG-001"));
  }
}
