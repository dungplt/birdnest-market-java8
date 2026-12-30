package com.birdnest.market.listing.controller;

import static com.birdnest.market.listing.ListingTestSupport.line;
import static com.birdnest.market.listing.ListingTestSupport.postBody;
import static com.birdnest.market.listing.ListingTestSupport.promotionBody;
import static com.birdnest.market.listing.ListingTestSupport.specialTag;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.MutableClock;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.listing.ListingTestSupport;
import com.birdnest.market.product.ProductTestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** API tests of the records of the tag and promotion changes. */
class PromotionChangeApiTest extends PostgresTestBase {

  private static final String PATH = "/api/admin/promotion-changes";
  private static final long PRICE = 1800000L;
  private static final int VALUE = 50;
  private static final int TWO = 2;
  private static final long NANOS = 123456789L;
  private static final Duration DAY = Duration.ofDays(1);

  private final MockMvc mockMvc;
  private final ListingTestSupport listings;
  private final ProductTestSupport products;
  private final ApiTestSupport support;
  private final MutableClock clock;
  private final ObjectMapper objectMapper;

  private String admin;
  private long adminId;

  @Autowired
  PromotionChangeApiTest(MockMvc mockMvc, ListingTestSupport listings,
      ProductTestSupport products, ApiTestSupport support, MutableClock clock,
      ObjectMapper objectMapper) {
    this.mockMvc = mockMvc;
    this.listings = listings;
    this.products = products;
    this.support = support;
    this.clock = clock;
    this.objectMapper = objectMapper;
  }

  @BeforeEach
  void loginAsAdmin() throws Exception {
    clock.reset();
    admin = products.adminToken();
    adminId = products.userId(admin);
  }

  @AfterEach
  void useRealClock() {
    clock.reset();
  }

  @Test
  void promotionChangeIsRecorded() throws Exception {
    long postId = newPost();
    Instant time = now();
    clock.setInstant(time);
    Instant end = time.plus(DAY);
    listings.promote(admin, postId, promotionBody(VALUE, end, specialTag("TET_GIFT", end),
        specialTag("FEATURED", null))).andExpect(status().isOk());

    JsonNode record = records("listingId", postId).get("items").get(0);

    assertEquals(adminId, record.get("adminId").asLong());
    assertEquals(time, Instant.parse(record.get("changedAt").asText()));
    assertEquals(postId, record.get("listingId").asLong());
    assertTrue(record.get("tagCode").isNull());
    assertEquals("priority=0, priorityEndsAt=null, specialTags=[]",
        record.get("before").asText());
    assertEquals("priority=50, priorityEndsAt=" + end
        + ", specialTags=[FEATURED(endsAt=null), TET_GIFT(endsAt=" + end + ")]",
        record.get("after").asText());
  }

  @Test
  void tagCreateAndUpdateAreRecorded() throws Exception {
    Instant time = now();
    clock.setInstant(time);
    String code = listings.newTag(admin, true);
    listings.switchTag(admin, code, false);

    JsonNode items = records("tagCode", code).get("items");

    assertEquals(TWO, items.size());
    for (JsonNode record : items) {
      assertEquals(adminId, record.get("adminId").asLong());
      assertEquals(time, Instant.parse(record.get("changedAt").asText()));
      assertEquals(code, record.get("tagCode").asText());
      assertTrue(record.get("listingId").isNull());
    }
    String created = "nameVi=\"Ten\", nameEn=\"Name\", special=true, active=true, "
        + "startsAt=null, endsAt=null";
    assertTrue(items.get(1).get("before").isNull());
    assertEquals(created, items.get(1).get("after").asText());
    assertEquals(created, items.get(0).get("before").asText());
    assertEquals(created.replace("active=true", "active=false"),
        items.get(0).get("after").asText());
  }

  @Test
  void changeOfNothingIsNotRecorded() throws Exception {
    long postId = newPost();
    Instant end = now().plus(DAY).truncatedTo(ChronoUnit.SECONDS).plusNanos(NANOS);
    String body = promotionBody(VALUE, end, specialTag("FEATURED", end));
    listings.promote(admin, postId, body).andExpect(status().isOk());
    listings.promote(admin, postId, body).andExpect(status().isOk());
    String code = listings.newTag(admin, true);
    listings.setTagPeriod(admin, code, end, end.plus(DAY));
    listings.setTagPeriod(admin, code, end, end.plus(DAY));

    assertEquals(1, records("listingId", postId).get("totalElements").asInt());
    assertEquals(TWO, records("tagCode", code).get("totalElements").asInt());
  }

  @Test
  void namesThatLookLikeFieldsAreRecorded() throws Exception {
    String code = listings.newTag(admin, false);
    renameTag(code, "A, nameEn=B", "C");
    renameTag(code, "A", "B, nameEn=C");

    // The create and both names.
    assertEquals(TWO + 1, records("tagCode", code).get("totalElements").asInt());
  }

  private void renameTag(String code, String nameVi, String nameEn) throws Exception {
    mockMvc.perform(put("/api/admin/tags/{code}", code)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(admin))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"nameVi\":\"" + nameVi + "\",\"nameEn\":\"" + nameEn
                + "\",\"active\":true}"))
        .andExpect(status().isOk());
  }

  @Test
  void refusedChangeIsNotRecorded() throws Exception {
    long postId = newPost();
    String code = listings.newTag(admin, false);
    listings.promote(admin, postId, promotionBody(VALUE, null, specialTag(code, null)))
        .andExpect(status().isBadRequest());
    Instant start = now().plus(DAY);
    assertEquals(1, records("tagCode", code).get("totalElements").asInt());
    mockMvc.perform(put("/api/admin/tags/{code}", code)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(admin))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"nameVi\":\"X\",\"nameEn\":\"X\",\"active\":true,\"startsAt\":\"" + start
                + "\",\"endsAt\":\"" + start + "\"}"))
        .andExpect(status().isBadRequest());

    assertEquals(0, records("listingId", postId).get("totalElements").asInt());
    assertEquals(1, records("tagCode", code).get("totalElements").asInt());
  }

  @Test
  void filtersByPostAndByTag() throws Exception {
    long first = newPost();
    long second = newPost();
    listings.promote(admin, first, promotionBody(VALUE, null)).andExpect(status().isOk());
    listings.promote(admin, second, promotionBody(VALUE, null)).andExpect(status().isOk());
    String code = listings.newTag(admin, false);

    assertEquals(first, records("listingId", first).get("items").get(0).get("listingId").asLong());
    assertEquals(1, records("listingId", first).get("totalElements").asInt());
    assertEquals(1, records("tagCode", code).get("totalElements").asInt());
    assertEquals(0, records("listingId", Long.MAX_VALUE).get("totalElements").asInt());
    assertEquals(0, read(get(PATH).param("listingId", "" + first).param("tagCode", code))
        .get("totalElements").asInt());
  }

  @Test
  void newestIsFirstWithPages() throws Exception {
    long postId = newPost();
    listings.promote(admin, postId, promotionBody(1, null)).andExpect(status().isOk());
    listings.promote(admin, postId, promotionBody(TWO, null)).andExpect(status().isOk());

    JsonNode first = read(get(PATH).param("listingId", "" + postId).param("size", "1"));
    JsonNode second = read(get(PATH).param("listingId", "" + postId).param("size", "1")
        .param("page", "1"));

    assertEquals(TWO, first.get("totalElements").asInt());
    assertTrue(first.get("items").get(0).get("after").asText().startsWith("priority=2,"));
    assertTrue(second.get("items").get(0).get("after").asText().startsWith("priority=1,"));
    assertTrue(read(get(PATH)).get("totalElements").asInt() >= TWO);
    mockMvc.perform(get(PATH).param("size", "0")
            .header(HttpHeaders.AUTHORIZATION, support.bearer(admin)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
  }

  @Test
  void unknownTagIsNotFound() throws Exception {
    mockMvc.perform(get(PATH).param("tagCode", "NOPE")
            .header(HttpHeaders.AUTHORIZATION, support.bearer(admin)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("TAG-001"));
  }

  @Test
  void visitorIsRefused() throws Exception {
    mockMvc.perform(get(PATH))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTH-001"));
  }

  @Test
  void sellerIsRefused() throws Exception {
    String seller = listings.sellerWithLocation();
    mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, support.bearer(seller)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("AUTH-002"));
  }

  private static Instant now() {
    return Instant.now().truncatedTo(ChronoUnit.MICROS);
  }

  private long newPost() throws Exception {
    return listings.idOf(listings.create(listings.sellerWithLocation(),
        postBody("Record", line("RAW_NEST", PRICE, "0", "G")))
        .andExpect(status().isCreated()));
  }

  private JsonNode records(String parameter, Object value) throws Exception {
    return read(get(PATH).param(parameter, String.valueOf(value)));
  }

  private JsonNode read(MockHttpServletRequestBuilder request) throws Exception {
    return objectMapper.readTree(mockMvc.perform(
            request.header(HttpHeaders.AUTHORIZATION, support.bearer(admin)))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsByteArray());
  }
}
