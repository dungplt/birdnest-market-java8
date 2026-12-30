package com.birdnest.market.listing.controller;

import static com.birdnest.market.listing.ListingTestSupport.line;
import static com.birdnest.market.listing.ListingTestSupport.postBody;
import static com.birdnest.market.listing.ListingTestSupport.promotionBody;
import static com.birdnest.market.listing.ListingTestSupport.specialTag;
import static com.birdnest.market.listing.ListingTestSupport.withTags;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.MutableClock;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.listing.ListingTestSupport;
import com.birdnest.market.product.ProductTestSupport;
import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** API tests of the promotion of a post: the priority and the special tags. */
class AdminPromotionApiTest extends PostgresTestBase {

  private static final String PATH = "/api/admin/listings/{id}/promotion";
  private static final String DETAIL_PATH = "/api/listings/{id}";
  private static final String FEATURED = "FEATURED";
  private static final String TET_GIFT = "TET_GIFT";
  private static final String CODE = "$.code";
  private static final String TAG_CODES = "$.specialTags[*].code";
  private static final String PRIORITY = "$.priority";
  private static final String PRIORITY_END = "$.priorityEndsAt";
  private static final long PRICE = 1800000L;
  private static final long MISSING_ID = Long.MAX_VALUE;
  private static final int VALUE = 50;
  private static final int MAX_TAGS = 10;
  private static final int VERY_MANY = 100_000;
  private static final Duration SOON = Duration.ofMinutes(1);
  private static final Duration LATER = Duration.ofMinutes(2);
  private static final Duration DAY = Duration.ofDays(1);
  private static final Duration TOO_FAR = Duration.ofDays(3651);
  private static final Duration FAST = Duration.ofSeconds(5);

  private final MockMvc mockMvc;
  private final ListingTestSupport listings;
  private final ProductTestSupport products;
  private final MutableClock clock;

  private String admin;
  private String seller;
  private long postId;

  @Autowired
  AdminPromotionApiTest(MockMvc mockMvc, ListingTestSupport listings,
      ProductTestSupport products, MutableClock clock) {
    this.mockMvc = mockMvc;
    this.listings = listings;
    this.products = products;
    this.clock = clock;
  }

  @BeforeEach
  void createPost() throws Exception {
    clock.reset();
    admin = products.adminToken();
    seller = listings.sellerWithLocation();
    postId = listings.idOf(listings.create(seller,
        withTags(postBody("Promoted", line("RAW_NEST", PRICE, "0", "G")), "GIFT")));
  }

  @AfterEach
  void useRealClock() {
    clock.reset();
  }

  @Test
  void adminSetsPriorityAndTags() throws Exception {
    Instant end = later(DAY);

    promote(promotionBody(VALUE, end, specialTag(TET_GIFT, null), specialTag(FEATURED, end)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.listingId").value(postId))
        .andExpect(jsonPath(PRIORITY).value(VALUE))
        .andExpect(jsonPath(PRIORITY_END).value(end.toString()))
        .andExpect(jsonPath(TAG_CODES, contains(FEATURED, TET_GIFT)))
        .andExpect(jsonPath("$.specialTags[0].endsAt").value(end.toString()));
  }

  @Test
  void adminReadsPromotion() throws Exception {
    listings.promotion(admin, postId)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.listingId").value(postId))
        .andExpect(jsonPath(PRIORITY).value(0))
        .andExpect(jsonPath(PRIORITY_END).value(nullValue()))
        .andExpect(jsonPath(TAG_CODES, hasSize(0)));
    Instant end = later(DAY);
    promote(promotionBody(VALUE, end, specialTag(FEATURED, null))).andExpect(status().isOk());

    listings.promotion(admin, postId)
        .andExpect(jsonPath(PRIORITY).value(VALUE))
        .andExpect(jsonPath(PRIORITY_END).value(end.toString()))
        .andExpect(jsonPath(TAG_CODES, contains(FEATURED)))
        .andExpect(jsonPath("$.specialTags[0].endsAt").value(nullValue()));
  }

  @Test
  void replaceRemovesOldSpecialTags() throws Exception {
    promote(promotionBody(0, null, specialTag(FEATURED, null))).andExpect(status().isOk());

    promote(promotionBody(0, null, specialTag(TET_GIFT, null)))
        .andExpect(jsonPath(TAG_CODES, contains(TET_GIFT)));
    listings.promotion(admin, postId).andExpect(jsonPath(TAG_CODES, contains(TET_GIFT)));
  }

  @Test
  void emptyListRemovesSpecialTags() throws Exception {
    promote(promotionBody(0, null, specialTag(FEATURED, null))).andExpect(status().isOk());

    promote(promotionBody(0, null)).andExpect(jsonPath(TAG_CODES, hasSize(0)));
    listings.promotion(admin, postId).andExpect(jsonPath(TAG_CODES, hasSize(0)));
  }

  @Test
  void commonTagsStay() throws Exception {
    promote(promotionBody(0, null, specialTag(FEATURED, null))).andExpect(status().isOk());
    promote(promotionBody(0, null)).andExpect(status().isOk());

    mockMvc.perform(get(DETAIL_PATH, postId))
        .andExpect(jsonPath("$.tags[*].code", contains("GIFT")));
  }

  @Test
  void switchedOffSpecialTagStays() throws Exception {
    String code = listings.newTag(admin, true);
    promote(promotionBody(0, null, specialTag(code, null))).andExpect(status().isOk());
    listings.switchTag(admin, code, false);

    listings.promotion(admin, postId).andExpect(jsonPath(TAG_CODES, contains(code)));
    promote(promotionBody(VALUE, null, specialTag(code, null)))
        .andExpect(status().isOk())
        .andExpect(jsonPath(TAG_CODES, contains(code)));
  }

  @Test
  void endedPromotionIsNotReturned() throws Exception {
    Instant end = later(SOON);
    promote(promotionBody(VALUE, end, specialTag(FEATURED, end))).andExpect(status().isOk());

    clock.advance(LATER);
    admin = products.adminToken();

    listings.promotion(admin, postId)
        .andExpect(jsonPath(PRIORITY).value(0))
        .andExpect(jsonPath(PRIORITY_END).value(nullValue()))
        .andExpect(jsonPath(TAG_CODES, hasSize(0)));
  }

  @Test
  void adminChangesEndDateOfKeptTag() throws Exception {
    promote(promotionBody(0, null, specialTag(FEATURED, later(DAY)))).andExpect(status().isOk());
    Instant end = later(DAY.plus(DAY));

    promote(promotionBody(0, null, specialTag(FEATURED, end))).andExpect(status().isOk());

    listings.promotion(admin, postId)
        .andExpect(jsonPath(TAG_CODES, contains(FEATURED)))
        .andExpect(jsonPath("$.specialTags[0].endsAt").value(end.toString()));
  }

  @Test
  void endedTagCanBeSetAgain() throws Exception {
    promote(promotionBody(0, null, specialTag(FEATURED, later(SOON))))
        .andExpect(status().isOk());
    clock.advance(LATER);
    admin = products.adminToken();

    promote(promotionBody(0, null, specialTag(FEATURED, null)))
        .andExpect(status().isOk())
        .andExpect(jsonPath(TAG_CODES, contains(FEATURED)));
  }

  @Test
  void priorityOutOfRangeIsRejected() throws Exception {
    assertInvalid(promote(promotionBody(-1, null)));
    assertInvalid(promote(promotionBody(ValidationLimits.PRIORITY_MAX + 1, null)));
    promote(promotionBody(ValidationLimits.PRIORITY_MAX, null)).andExpect(status().isOk());
  }

  @Test
  void fractionPriorityIsRejected() throws Exception {
    assertInvalid(promote("{\"priority\":1.5,\"specialTags\":[]}"));
  }

  @Test
  void missingPriorityIsRejected() throws Exception {
    assertInvalid(promote("{\"specialTags\":[]}"));
    assertInvalid(promote("{\"priority\":1}"));
  }

  @Test
  void pastEndDateIsRejected() throws Exception {
    Instant past = clock.instant().minus(SOON);

    assertInvalid(promote(promotionBody(VALUE, past)));
    assertInvalid(promote(promotionBody(0, null, specialTag(FEATURED, past))));
  }

  @Test
  void tooFarEndDateIsRejected() throws Exception {
    Instant far = later(TOO_FAR);

    assertInvalid(promote(promotionBody(VALUE, far)));
    assertInvalid(promote(promotionBody(0, null, specialTag(FEATURED, far))));
  }

  @Test
  void endDateWithoutPriorityIsRejected() throws Exception {
    assertInvalid(promote(promotionBody(0, later(DAY))));
  }

  @Test
  void malformedDateIsRejected() throws Exception {
    promote("{\"priority\":1,\"priorityEndsAt\":\"2027-01-31T17:00:00\",\"specialTags\":[]}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(CODE).value("COM-002"));
  }

  @Test
  void emptyDateIsRejected() throws Exception {
    promote("{\"priority\":1,\"priorityEndsAt\":\"\",\"specialTags\":[]}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(CODE).value("COM-002"));
    promote(promotionBody(0, null, "{\"code\":\"FEATURED\",\"endsAt\":\"\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(CODE).value("COM-002"));
  }

  @Test
  void moreThanTenSpecialTagsAreRejected() throws Exception {
    // Ten unknown codes pass the limit and are then not found.
    assertTagNotFound(promote(promotionBody(0, null, unknownTags(MAX_TAGS))));
    assertInvalid(promote(promotionBody(0, null, unknownTags(MAX_TAGS + 1))));
  }

  @Test
  void promotionKeepsTimeOfLastChange() throws Exception {
    String before = updatedAt();
    clock.advance(SOON);

    promote(promotionBody(VALUE, null, specialTag(FEATURED, null))).andExpect(status().isOk());

    assertEquals(before, updatedAt());
  }

  @Test
  void commonTagIsRefused() throws Exception {
    promote(promotionBody(VALUE, null, specialTag("WHOLESALE", null)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(CODE).value("TAG-004"));
    listings.promotion(admin, postId).andExpect(jsonPath(PRIORITY).value(0));
  }

  @Test
  void unknownTagIsNotFound() throws Exception {
    assertTagNotFound(promote(promotionBody(VALUE, null, specialTag("NOPE", null))));
    listings.promotion(admin, postId).andExpect(jsonPath(PRIORITY).value(0));
  }

  @Test
  void repeatedTagIsRejected() throws Exception {
    assertInvalid(promote(promotionBody(0, null,
        specialTag(FEATURED, null), specialTag(FEATURED, null))));
    assertInvalid(promote(promotionBody(0, null,
        specialTag(FEATURED, null), specialTag(FEATURED, later(DAY)))));
  }

  @Test
  void nullSpecialTagIsRejected() throws Exception {
    assertInvalid(promote(promotionBody(0, null, "null")));
  }

  @Test
  void specialTagWithoutCodeIsRejected() throws Exception {
    assertInvalid(promote(promotionBody(0, null, "{\"endsAt\":null}")));
  }

  @Test
  void specialTagWithNulCharacterIsNotFound() throws Exception {
    assertTagNotFound(promote(promotionBody(0, null, specialTag("FEATURED\\u0000", null))));
  }

  @Test
  void veryLongSpecialTagListIsRejectedFast() throws Exception {
    String body = "{\"priority\":1,\"specialTags\":["
        + String.join(",", Collections.nCopies(VERY_MANY, "null")) + "]}";

    assertTimeout(FAST, () -> {
      assertInvalid(promote(body));
    });
  }

  @Test
  void unknownPostIsNotFound() throws Exception {
    listings.promotion(admin, MISSING_ID)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath(CODE).value("LST-001"));
    listings.promote(admin, MISSING_ID, promotionBody(VALUE, null))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath(CODE).value("LST-001"));
  }

  @Test
  void promotionWorksOnSwitchedOffPost() throws Exception {
    listings.setActive(seller, postId, false).andExpect(status().isOk());

    promote(promotionBody(VALUE, null, specialTag(FEATURED, null)))
        .andExpect(status().isOk())
        .andExpect(jsonPath(PRIORITY).value(VALUE));
    listings.promotion(admin, postId).andExpect(status().isOk());
  }

  @Test
  void visitorIsRefused() throws Exception {
    mockMvc.perform(get(PATH, postId)).andExpect(status().isUnauthorized());
    mockMvc.perform(put(PATH, postId).contentType(MediaType.APPLICATION_JSON)
            .content(promotionBody(VALUE, null)))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath(CODE).value("AUTH-001"));
  }

  @Test
  void sellerIsRefused() throws Exception {
    listings.promotion(seller, postId).andExpect(status().isForbidden());
    listings.promote(seller, postId, promotionBody(VALUE, null))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath(CODE).value("AUTH-002"));
  }

  private static String[] unknownTags(int count) {
    return IntStream.range(0, count)
        .mapToObj(index -> specialTag("NOPE_" + index, null))
        .toArray(String[]::new);
  }

  private String updatedAt() throws Exception {
    String body = mockMvc.perform(get(DETAIL_PATH, postId)).andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString();
    return JsonPath.read(body, "$.updatedAt");
  }

  private Instant later(Duration duration) {
    // Whole seconds, so the text of the answer is the text of the request.
    return clock.instant().plus(duration).truncatedTo(ChronoUnit.SECONDS);
  }

  private ResultActions promote(String body) throws Exception {
    return listings.promote(admin, postId, body);
  }

  @Test
  void specialTagOutsideItsPeriodIsAcceptedAndKept() throws Exception {
    String code = listings.newTag(admin, true);
    Instant start = clock.instant().plus(SOON);
    listings.setTagPeriod(admin, code, start, start.plus(SOON));
    String body = promotionBody(0, null, specialTag(code, null));

    listings.promote(admin, postId, body)
        .andExpect(status().isOk())
        .andExpect(jsonPath(TAG_CODES, contains(code)));
    listings.promotion(admin, postId).andExpect(jsonPath(TAG_CODES, contains(code)));
    clock.advance(LATER.plus(SOON));
    listings.promote(admin, postId, body)
        .andExpect(status().isOk())
        .andExpect(jsonPath(TAG_CODES, contains(code)));
    listings.promotion(admin, postId).andExpect(jsonPath(TAG_CODES, contains(code)));
  }

  private static void assertInvalid(ResultActions result) throws Exception {
    result.andExpect(status().isBadRequest())
        .andExpect(jsonPath(CODE).value("COM-001"));
  }

  private static void assertTagNotFound(ResultActions result) throws Exception {
    result.andExpect(status().isNotFound())
        .andExpect(jsonPath(CODE).value("TAG-001"));
  }
}
