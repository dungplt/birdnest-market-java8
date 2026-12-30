package com.birdnest.market.listing.controller;

import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.MutableClock;
import com.birdnest.market.common.PostgresTestBase;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** API tests of the tag list: the public list and the admin list, create, and update. */
class TagApiTest extends PostgresTestBase {

  private static final String PUBLIC_PATH = "/api/tags";
  private static final String ADMIN_PATH = "/api/admin/tags";
  private static final String ADMIN_TAG_PATH = "/api/admin/tags/{code}";
  private static final String ACCESS_TOKEN = "accessToken";
  private static final String TEST_PASSWORD = "Password#123";
  private static final String ERROR_CODE = "$.code";
  private static final String COM_001 = "COM-001";
  private static final String CODE = "code";
  private static final String NAME_VI = "nameVi";
  private static final String NAME_EN = "nameEn";
  private static final String SPECIAL = "special";
  private static final String ACTIVE = "active";
  private static final int NAME_TOO_LONG = 51;
  private static final int CODE_MAX = 50;
  private static final String STARTS = "$.startsAt";
  private static final String ENDS = "$.endsAt";
  private static final Duration HOUR = Duration.ofHours(1);
  private static final Duration DAY = Duration.ofDays(1);
  private static final Duration TOO_FAR = Duration.ofDays(3651);

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final ObjectMapper objectMapper;
  private final MutableClock clock;

  @Autowired
  TagApiTest(MockMvc mockMvc, ApiTestSupport support, ObjectMapper objectMapper,
      MutableClock clock) {
    this.clock = clock;
    this.mockMvc = mockMvc;
    this.support = support;
    this.objectMapper = objectMapper;
  }

  @Test
  void visitorReadsActiveTags() throws Exception {
    String admin = adminToken();
    String off = newCode();
    create(admin, off, false);
    update(admin, off, "Off", "Off", false).andExpect(status().isOk());
    final String special = newCode();
    create(admin, special, true);

    JsonNode list = read(get(PUBLIC_PATH), null);

    List<String> codes = codes(list);
    assertFalse(codes.contains(off));
    assertTrue(codes.contains("GIFT"));
    // TET_GIFT starts switched off.
    assertFalse(codes.contains("TET_GIFT"));
    // "T_..." sorts after "GIFT" by code, so only the special mark puts it first.
    assertTrue(codes.indexOf("FEATURED") < codes.indexOf(special));
    assertTrue(codes.indexOf(special) < codes.indexOf("GIFT"));
    JsonNode featured = list.get(codes.indexOf("FEATURED"));
    assertEquals("Nổi bật", featured.get(NAME_VI).asText());
    assertEquals("Featured", featured.get(NAME_EN).asText());
    assertTrue(featured.get(SPECIAL).asBoolean());
    assertFalse(featured.has(ACTIVE));
  }

  @Test
  void adminListsAllTags() throws Exception {
    String admin = adminToken();
    String off = newCode();
    create(admin, off, true);
    update(admin, off, "Off", "Off", false).andExpect(status().isOk());

    JsonNode list = read(get(ADMIN_PATH), admin);

    List<String> codes = codes(list);
    assertFalse(list.get(codes.indexOf(off)).get(ACTIVE).asBoolean());
    assertTrue(list.get(codes.indexOf("GIFT")).get(ACTIVE).asBoolean());
    assertTrue(codes.indexOf(off) < codes.indexOf("GIFT"));
  }

  @Test
  void adminAddsTag() throws Exception {
    String admin = adminToken();
    String code = newCode();

    send(post(ADMIN_PATH), admin, tag(code, "Ten", "Name", false))
        .andExpect(status().isCreated())
        .andExpect(jsonPath(ERROR_CODE).value(code))
        .andExpect(jsonPath("$.nameVi").value("Ten"))
        .andExpect(jsonPath("$.nameEn").value("Name"))
        .andExpect(jsonPath("$.special").value(false))
        .andExpect(jsonPath("$.active").value(true));
    assertTrue(codes(read(get(PUBLIC_PATH), null)).contains(code));
  }

  @Test
  void duplicateCodeIsRefused() throws Exception {
    String admin = adminToken();
    send(post(ADMIN_PATH), admin, tag("GIFT", "Other", "Other", true))
        .andExpect(status().isConflict())
        .andExpect(jsonPath(ERROR_CODE).value("TAG-003"));
    JsonNode list = read(get(ADMIN_PATH), admin);
    assertEquals("Gift", list.get(codes(list).indexOf("GIFT")).get(NAME_EN).asText());
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "gift", "1GIFT", "_GIFT", "GI-FT", "GI FT", "GIFT\n"})
  void invalidCodeIsRejected(String code) throws Exception {
    assertInvalid(post(ADMIN_PATH), tag(code, "Ten", "Name", false));
  }

  @Test
  void tooLongOrMissingCodeIsRejected() throws Exception {
    assertInvalid(post(ADMIN_PATH), tag(longText('A', CODE_MAX + 1), "Ten", "Name", false));
    assertInvalid(post(ADMIN_PATH), tag("A", "Ten", "Name", false).putNull(CODE));
  }

  @Test
  void invalidNamesAreRejected() throws Exception {
    String[] names = {"", "   ", longText('a', NAME_TOO_LONG), "a\u0000b", "a\nb"};
    for (String name : names) {
      assertInvalid(post(ADMIN_PATH), tag(newCode(), name, "Name", false));
      assertInvalid(post(ADMIN_PATH), tag(newCode(), "Ten", name, false));
      assertInvalid(put(ADMIN_TAG_PATH, "GIFT"), change(name, "Name", true));
      assertInvalid(put(ADMIN_TAG_PATH, "GIFT"), change("Ten", name, true));
    }
    assertInvalid(post(ADMIN_PATH), tag(newCode(), "Ten", "Name", false).putNull(NAME_VI));
    assertInvalid(put(ADMIN_TAG_PATH, "GIFT"), change("Ten", "Name", true).putNull(NAME_EN));
  }

  @Test
  void missingSpecialIsRejected() throws Exception {
    ObjectNode body = tag(newCode(), "Ten", "Name", false);
    body.remove(SPECIAL);
    assertInvalid(post(ADMIN_PATH), body);
    ObjectNode update = change("Ten", "Name", true);
    update.remove(ACTIVE);
    assertInvalid(put(ADMIN_TAG_PATH, "GIFT"), update);
  }

  @Test
  void adminRenamesTag() throws Exception {
    String admin = adminToken();
    String code = newCode();
    create(admin, code, true);

    update(admin, code, "Moi", "New", true)
        .andExpect(status().isOk())
        .andExpect(jsonPath(ERROR_CODE).value(code))
        .andExpect(jsonPath("$.nameVi").value("Moi"))
        .andExpect(jsonPath("$.nameEn").value("New"))
        .andExpect(jsonPath("$.special").value(true))
        .andExpect(jsonPath("$.active").value(true));
    JsonNode list = read(get(PUBLIC_PATH), null);
    assertEquals("New", list.get(codes(list).indexOf(code)).get(NAME_EN).asText());
  }

  @Test
  void adminSwitchesTagOffAndOn() throws Exception {
    String admin = adminToken();
    String code = newCode();
    create(admin, code, false);

    update(admin, code, "Ten", "Name", false).andExpect(jsonPath("$.active").value(false));
    assertFalse(codes(read(get(PUBLIC_PATH), null)).contains(code));
    update(admin, code, "Ten", "Name", true).andExpect(jsonPath("$.active").value(true));
    assertTrue(codes(read(get(PUBLIC_PATH), null)).contains(code));
  }

  @Test
  void unknownTagIsNotFound() throws Exception {
    String admin = adminToken();
    for (String code : new String[] {"NO_SUCH_TAG", "gift"}) {
      update(admin, code, "Ten", "Name", true)
          .andExpect(status().isNotFound())
          .andExpect(jsonPath(ERROR_CODE).value("TAG-001"));
    }
  }

  @Test
  void visitorIsRefused() throws Exception {
    for (ResultActions result : callEachAdminPath(null)) {
      result.andExpect(status().isUnauthorized())
          .andExpect(jsonPath(ERROR_CODE).value("AUTH-001"));
    }
  }

  @Test
  void sellerIsRefused() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    String token = support.login(phone, TEST_PASSWORD).get(ACCESS_TOKEN).asText();
    for (ResultActions result : callEachAdminPath(token)) {
      result.andExpect(status().isForbidden())
          .andExpect(jsonPath(ERROR_CODE).value("AUTH-002"));
    }
  }

  @Test
  void createWithoutPeriodHasNoLimit() throws Exception {
    send(post(ADMIN_PATH), adminToken(), tag(newCode(), "Ten", "Name", true))
        .andExpect(status().isCreated())
        .andExpect(jsonPath(STARTS).value(nullValue()))
        .andExpect(jsonPath(ENDS).value(nullValue()));
  }

  @Test
  void createWithOneDateSetsOnlyThatLimit() throws Exception {
    String admin = adminToken();
    Instant time = Instant.now().plus(DAY).truncatedTo(ChronoUnit.SECONDS);

    send(post(ADMIN_PATH), admin, tag(newCode(), "Ten", "Name", true).put("startsAt",
        time.toString()))
        .andExpect(status().isCreated())
        .andExpect(jsonPath(STARTS).value(time.toString()))
        .andExpect(jsonPath(ENDS).value(nullValue()));
    send(post(ADMIN_PATH), admin, tag(newCode(), "Ten", "Name", true).put("endsAt",
        time.toString()))
        .andExpect(status().isCreated())
        .andExpect(jsonPath(STARTS).value(nullValue()))
        .andExpect(jsonPath(ENDS).value(time.toString()));
  }

  @Test
  void adminSetsPeriod() throws Exception {
    String admin = adminToken();
    String code = newCode();
    create(admin, code, true);

    send(put(ADMIN_TAG_PATH, code), admin, change("Ten", "Name", true)
        .put("startsAt", "2027-01-01T07:00:00+07:00")
        .put("endsAt", "2027-02-01T00:00:00Z"))
        .andExpect(status().isOk())
        .andExpect(jsonPath(STARTS).value("2027-01-01T00:00:00Z"))
        .andExpect(jsonPath(ENDS).value("2027-02-01T00:00:00Z"));

    JsonNode list = read(get(ADMIN_PATH), admin);
    JsonNode saved = list.get(codes(list).indexOf(code));
    assertEquals("2027-01-01T00:00:00Z", saved.get("startsAt").asText());
    assertEquals("2027-02-01T00:00:00Z", saved.get("endsAt").asText());
  }

  @Test
  void updateWithoutPeriodRemovesIt() throws Exception {
    String admin = adminToken();
    String code = newCode();
    create(admin, code, true);
    send(put(ADMIN_TAG_PATH, code), admin, change("Ten", "Name", true)
        .put("startsAt", Instant.now().plus(DAY).toString())
        .put("endsAt", Instant.now().plus(DAY).plus(DAY).toString()))
        .andExpect(status().isOk());

    update(admin, code, "Ten", "Name", true)
        .andExpect(jsonPath(STARTS).value(nullValue()))
        .andExpect(jsonPath(ENDS).value(nullValue()));
    assertTrue(codes(read(get(PUBLIC_PATH), null)).contains(code));
  }

  @Test
  void endBeforeStartIsRejected() throws Exception {
    String start = Instant.now().plus(DAY).toString();
    for (String end : new String[] {start, Instant.now().toString()}) {
      assertInvalid(post(ADMIN_PATH),
          tag(newCode(), "Ten", "Name", true).put("startsAt", start).put("endsAt", end));
      assertInvalid(put(ADMIN_TAG_PATH, "FEATURED"),
          change("Ten", "Name", true).put("startsAt", start).put("endsAt", end));
    }
  }

  @Test
  void tooFarPeriodIsRejected() throws Exception {
    String future = Instant.now().plus(TOO_FAR).toString();
    String past = Instant.now().minus(TOO_FAR).toString();
    for (String field : new String[] {"startsAt", "endsAt"}) {
      for (String time : new String[] {future, past}) {
        assertInvalid(post(ADMIN_PATH), tag(newCode(), "Ten", "Name", true).put(field, time));
        assertInvalid(put(ADMIN_TAG_PATH, "FEATURED"),
            change("Ten", "Name", true).put(field, time));
      }
    }
  }

  @Test
  void emptyPeriodDateIsRejected() throws Exception {
    String admin = adminToken();
    for (String field : new String[] {"startsAt", "endsAt"}) {
      assertUnreadable(send(post(ADMIN_PATH), admin,
          tag(newCode(), "Ten", "Name", true).put(field, "")));
      assertUnreadable(send(put(ADMIN_TAG_PATH, "FEATURED"), admin,
          change("Ten", "Name", true).put(field, "")));
    }
  }

  @Test
  void visitorSeesTagOnlyInItsPeriod() throws Exception {
    String admin = adminToken();
    String code = newCode();
    create(admin, code, true);
    Instant start = Instant.now().plus(HOUR).truncatedTo(ChronoUnit.SECONDS);
    Instant end = start.plus(HOUR);
    send(put(ADMIN_TAG_PATH, code), admin, change("Ten", "Name", true)
        .put("startsAt", start.toString()).put("endsAt", end.toString()))
        .andExpect(status().isOk());
    try {
      assertFalse(codes(read(get(PUBLIC_PATH), null)).contains(code));
      clock.setInstant(start);
      assertTrue(codes(read(get(PUBLIC_PATH), null)).contains(code));
      clock.setInstant(end);
      assertFalse(codes(read(get(PUBLIC_PATH), null)).contains(code));
    } finally {
      clock.reset();
    }
  }

  private static void assertUnreadable(ResultActions result) throws Exception {
    result.andExpect(status().isBadRequest()).andExpect(jsonPath(ERROR_CODE).value("COM-002"));
  }

  private List<ResultActions> callEachAdminPath(String token) throws Exception {
    List<ResultActions> results = new ArrayList<>();
    results.add(send(get(ADMIN_PATH), token, null));
    results.add(send(post(ADMIN_PATH), token, tag(newCode(), "Ten", "Name", false)));
    results.add(send(put(ADMIN_TAG_PATH, "GIFT"), token, change("Ten", "Name", true)));
    return results;
  }

  private String adminToken() throws Exception {
    return support.createAdmin().get(ACCESS_TOKEN).asText();
  }

  private String newCode() {
    return "T_" + support.nextPhone();
  }

  private static String longText(char letter, int length) {
    StringBuilder text = new StringBuilder();
    for (int i = 0; i < length; i++) {
      text.append(letter);
    }
    return text.toString();
  }

  private ObjectNode tag(String code, String nameVi, String nameEn, boolean special) {
    return objectMapper.createObjectNode()
        .put(CODE, code)
        .put(NAME_VI, nameVi)
        .put(NAME_EN, nameEn)
        .put(SPECIAL, special);
  }

  private ObjectNode change(String nameVi, String nameEn, boolean active) {
    return objectMapper.createObjectNode()
        .put(NAME_VI, nameVi)
        .put(NAME_EN, nameEn)
        .put(ACTIVE, active);
  }

  private void create(String token, String code, boolean special) throws Exception {
    send(post(ADMIN_PATH), token, tag(code, "Ten", "Name", special))
        .andExpect(status().isCreated());
  }

  private ResultActions update(String token, String code, String nameVi, String nameEn,
      boolean active) throws Exception {
    return send(put(ADMIN_TAG_PATH, code), token, change(nameVi, nameEn, active));
  }

  private void assertInvalid(MockHttpServletRequestBuilder request, ObjectNode body)
      throws Exception {
    send(request, adminToken(), body)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(ERROR_CODE).value(COM_001));
  }

  private JsonNode read(MockHttpServletRequestBuilder request, String token) throws Exception {
    // Bytes, not text: the mock response reads text as ISO 8859-1.
    return objectMapper.readTree(send(request, token, null).andExpect(status().isOk())
        .andReturn().getResponse().getContentAsByteArray());
  }

  private ResultActions send(MockHttpServletRequestBuilder request, String token,
      ObjectNode body) throws Exception {
    if (token != null) {
      request.header(HttpHeaders.AUTHORIZATION, support.bearer(token));
    }
    if (body != null) {
      request.contentType(MediaType.APPLICATION_JSON).content(body.toString());
    }
    return mockMvc.perform(request);
  }

  private static List<String> codes(JsonNode list) {
    List<String> codes = new ArrayList<>();
    for (JsonNode tag : list) {
      codes.add(tag.get(CODE).asText());
    }
    return codes;
  }
}
