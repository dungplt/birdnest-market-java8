package com.birdnest.market.account.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.MutableClock;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.common.ValidationLimits;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.Arrays;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * API tests of seller requests (endpoint 10), the own request, and the admin review of them
 * (endpoints 15 to 18).
 */
class SellerApiTest extends PostgresTestBase {

  private static final String PASSWORD = "Password#123";
  private static final String BUSINESS_NAME = "Nest Shop";
  private static final String NOTE = "Sells bird nests";
  private static final String REASON = "Missing license";
  private static final String BAD_STATUS = "BOGUS";
  private static final String PENDING = "PENDING";
  private static final String APPROVED = "APPROVED";
  private static final String REJECTED = "REJECTED";
  private static final String SUBMIT_PATH = "/api/seller-requests";
  private static final String OWN_REQUEST_PATH = SUBMIT_PATH + "/me";
  private static final String ME_PATH = "/api/accounts/me";
  private static final String ADMIN_REQUESTS_PATH = "/api/admin/seller-requests";
  private static final String APPROVE_PATH = ADMIN_REQUESTS_PATH + "/{id}/approve";
  private static final String REJECT_PATH = ADMIN_REQUESTS_PATH + "/{id}/reject";
  private static final String REVOKE_PATH = "/api/admin/users/{id}/seller/revoke";
  private static final String STATUS_PARAM = "status";
  private static final String PAGE_PARAM = "page";
  private static final String SIZE_PARAM = "size";
  private static final int FIRST_PAGE = 0;
  private static final int SCAN_PAGE_SIZE = ValidationLimits.PAGE_SIZE_MAX;
  private static final long UNKNOWN_ID = Long.MAX_VALUE;

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final MutableClock clock;
  private final ObjectMapper objectMapper;

  @Autowired
  SellerApiTest(MockMvc mockMvc, ApiTestSupport support, MutableClock clock,
      ObjectMapper objectMapper) {
    this.mockMvc = mockMvc;
    this.support = support;
    this.clock = clock;
    this.objectMapper = objectMapper;
  }

  @BeforeEach
  void resetClock() {
    clock.reset();
  }

  @Test
  void submitCreatesPendingRequest() throws Exception {
    String token = userToken();
    long userId = meBody(token).get("id").asLong();

    submit(token, requestBody(BUSINESS_NAME, NOTE))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value(PENDING))
        .andExpect(jsonPath("$.userId").value(userId))
        .andExpect(jsonPath("$.businessName").value(BUSINESS_NAME))
        .andExpect(jsonPath("$.note").value(NOTE));
  }

  @Test
  void submitRejectsBlankBusinessName() throws Exception {
    submit(userToken(), requestBody("", NOTE))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
  }

  @Test
  void submitRejectsSecondPending() throws Exception {
    String token = userToken();
    createPending(token);

    submit(token, requestBody(BUSINESS_NAME, NOTE))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("SEL-001"));
  }

  @Test
  void submitRejectsWhenAlreadySeller() throws Exception {
    String token = userToken();
    long requestId = createPending(token).get("id").asLong();
    approve(adminToken(), requestId).andExpect(status().isOk());

    submit(token, requestBody(BUSINESS_NAME, NOTE))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("SEL-002"));
  }

  @Test
  void submitAfterRejectionIsAllowed() throws Exception {
    String token = userToken();
    long requestId = createPending(token).get("id").asLong();
    reject(adminToken(), requestId, REASON).andExpect(status().isOk());

    submit(token, requestBody(BUSINESS_NAME, NOTE))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value(PENDING));
  }

  @Test
  void submitAfterRevokeIsAllowed() throws Exception {
    String token = userToken();
    long requestId = createPending(token).get("id").asLong();
    approve(adminToken(), requestId).andExpect(status().isOk());
    long userId = meBody(token).get("id").asLong();
    revoke(adminToken(), userId).andExpect(status().isOk());

    submit(token, requestBody(BUSINESS_NAME, NOTE))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value(PENDING));
  }

  @Test
  void submitRequiresLogin() throws Exception {
    mockMvc.perform(post(SUBMIT_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .content(requestBody(BUSINESS_NAME, NOTE).toString()))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTH-001"));
  }

  @Test
  void ownRequestShowsNewestOfCallerOnly() throws Exception {
    String token = userToken();
    long firstId = createPending(token).get("id").asLong();
    reject(adminToken(), firstId, REASON).andExpect(status().isOk());
    createPending(userToken());

    ownRequest(token)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(firstId))
        .andExpect(jsonPath("$.status").value(REJECTED))
        .andExpect(jsonPath("$.rejectReason").value(REASON));

    long secondId = createPending(token).get("id").asLong();
    ownRequest(token)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(secondId))
        .andExpect(jsonPath("$.status").value(PENDING));
  }

  @Test
  void ownRequestReturns404WhenNone() throws Exception {
    ownRequest(userToken())
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("SEL-003"));
  }

  @Test
  void ownRequestRequiresLogin() throws Exception {
    mockMvc.perform(get(OWN_REQUEST_PATH))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTH-001"));
  }

  @Test
  void listPendingByDefault() throws Exception {
    long requestId = createPending(userToken()).get("id").asLong();

    assertNotNull(findRequest(null, PENDING, requestId));
  }

  @Test
  void listByStatus() throws Exception {
    long requestId = createPending(userToken()).get("id").asLong();
    reject(adminToken(), requestId, REASON).andExpect(status().isOk());

    JsonNode found = findRequest(REJECTED, REJECTED, requestId);

    assertNotNull(found);
    assertEquals(REASON, found.get("rejectReason").asText());
  }

  @Test
  void listRejectsBadStatus() throws Exception {
    mockMvc.perform(get(ADMIN_REQUESTS_PATH)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(adminToken()))
            .param(STATUS_PARAM, BAD_STATUS))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
  }

  @Test
  void listForbiddenForUser() throws Exception {
    mockMvc.perform(get(ADMIN_REQUESTS_PATH)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(userToken())))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("AUTH-002"));
  }

  @Test
  void approveSetsSellerFlag() throws Exception {
    String token = userToken();
    long requestId = createPending(token).get("id").asLong();

    approve(adminToken(), requestId)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value(APPROVED))
        .andExpect(jsonPath("$.reviewedAt").isNotEmpty());
    assertEquals(true, meBody(token).get("seller").asBoolean());
  }

  @Test
  void approveUnknownReturns404() throws Exception {
    approve(adminToken(), UNKNOWN_ID)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("SEL-003"));
  }

  @Test
  void approveNotPendingReturns409() throws Exception {
    long requestId = createPending(userToken()).get("id").asLong();
    String admin = adminToken();
    approve(admin, requestId).andExpect(status().isOk());

    approve(admin, requestId)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("SEL-004"));
  }

  @Test
  void approveForbiddenForUser() throws Exception {
    long requestId = createPending(userToken()).get("id").asLong();

    approve(userToken(), requestId)
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("AUTH-002"));
    assertNotNull(findRequest(null, PENDING, requestId));
  }

  @Test
  void rejectStoresReason() throws Exception {
    long requestId = createPending(userToken()).get("id").asLong();

    reject(adminToken(), requestId, REASON)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value(REJECTED))
        .andExpect(jsonPath("$.rejectReason").value(REASON))
        .andExpect(jsonPath("$.reviewedAt").isNotEmpty());
  }

  @Test
  void rejectRequiresReason() throws Exception {
    long requestId = createPending(userToken()).get("id").asLong();

    mockMvc.perform(post(REJECT_PATH, requestId)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(adminToken()))
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.createObjectNode().toString()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("COM-001"));
  }

  @Test
  void rejectNotPendingReturns409() throws Exception {
    long requestId = createPending(userToken()).get("id").asLong();
    String admin = adminToken();
    approve(admin, requestId).andExpect(status().isOk());

    reject(admin, requestId, REASON)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("SEL-004"));
  }

  @Test
  void rejectUnknownReturns404() throws Exception {
    reject(adminToken(), UNKNOWN_ID, REASON)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("SEL-003"));
  }

  @Test
  void rejectForbiddenForUser() throws Exception {
    long requestId = createPending(userToken()).get("id").asLong();

    reject(userToken(), requestId, REASON)
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("AUTH-002"));
    assertNotNull(findRequest(null, PENDING, requestId));
  }

  @Test
  void revokeClearsSellerFlag() throws Exception {
    String token = userToken();
    long requestId = createPending(token).get("id").asLong();
    long userId = meBody(token).get("id").asLong();
    approve(adminToken(), requestId).andExpect(status().isOk());

    revoke(adminToken(), userId)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(userId))
        .andExpect(jsonPath("$.seller").value(false));
  }

  @Test
  void revokeNonSellerReturns409() throws Exception {
    long userId = meBody(userToken()).get("id").asLong();

    revoke(adminToken(), userId)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("SEL-005"));
  }

  @Test
  void revokeUnknownUserReturns404() throws Exception {
    revoke(adminToken(), UNKNOWN_ID)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("ACC-003"));
  }

  @Test
  void revokeForbiddenForUser() throws Exception {
    String token = userToken();
    long requestId = createPending(token).get("id").asLong();
    long userId = meBody(token).get("id").asLong();
    approve(adminToken(), requestId).andExpect(status().isOk());

    revoke(token, userId)
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("AUTH-002"));
    assertEquals(true, meBody(token).get("seller").asBoolean());
  }

  private String userToken() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, PASSWORD);
    return support.login(phone, PASSWORD).get("accessToken").asText();
  }

  private String adminToken() throws Exception {
    return support.loginAsSeedAdmin().get("accessToken").asText();
  }

  private JsonNode meBody(String token) throws Exception {
    MvcResult result = mockMvc.perform(get(ME_PATH)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(token)))
        .andExpect(status().isOk())
        .andReturn();
    return support.readJson(result);
  }

  private ObjectNode requestBody(String businessName, String note) {
    return objectMapper.createObjectNode()
        .put("businessName", businessName)
        .put("note", note);
  }

  private ResultActions submit(String token, ObjectNode body) throws Exception {
    return mockMvc.perform(post(SUBMIT_PATH)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(token))
        .contentType(MediaType.APPLICATION_JSON)
        .content(body.toString()));
  }

  private ResultActions ownRequest(String token) throws Exception {
    return mockMvc.perform(get(OWN_REQUEST_PATH)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(token)));
  }

  /** Submits a valid request and expects 201. */
  private JsonNode createPending(String token) throws Exception {
    MvcResult result = submit(token, requestBody(BUSINESS_NAME, NOTE))
        .andExpect(status().isCreated())
        .andReturn();
    return support.readJson(result);
  }

  private ResultActions approve(String token, long requestId) throws Exception {
    return mockMvc.perform(post(APPROVE_PATH, requestId)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(token)));
  }

  private ResultActions reject(String token, long requestId, String reason) throws Exception {
    return mockMvc.perform(post(REJECT_PATH, requestId)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(token))
        .contentType(MediaType.APPLICATION_JSON)
        .content(objectMapper.createObjectNode().put("reason", reason).toString()));
  }

  private ResultActions revoke(String token, long userId) throws Exception {
    return mockMvc.perform(post(REVOKE_PATH, userId)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(token))
        .contentType(MediaType.APPLICATION_JSON)
        .content(objectMapper.createObjectNode().put("reason", "Test revoke").toString()));
  }

  /**
   * Finds one request in the admin list. It reads the pages in order, because the list is sorted
   * oldest first and other tests leave rows behind. Every row it reads must have the expected
   * status.
   *
   * @return the item, or null when the request is not in the list
   */
  private JsonNode findRequest(String statusFilter, String expectedStatus, long requestId)
      throws Exception {
    String admin = adminToken();
    int totalPages = 1;
    for (int page = FIRST_PAGE; page < totalPages; page++) {
      JsonNode body = listPage(admin, statusFilter, page);
      totalPages = body.get("totalPages").asInt();
      for (JsonNode item : body.get("items")) {
        assertEquals(expectedStatus, item.get("status").asText());
        if (item.get("id").asLong() == requestId) {
          return item;
        }
      }
    }
    return null;
  }

  private JsonNode listPage(String token, String statusFilter, int page) throws Exception {
    MockHttpServletRequestBuilder request = get(ADMIN_REQUESTS_PATH)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(token))
        .param(PAGE_PARAM, String.valueOf(page))
        .param(SIZE_PARAM, String.valueOf(SCAN_PAGE_SIZE));
    if (statusFilter != null) {
      request = request.param(STATUS_PARAM, statusFilter);
    }
    MvcResult result = mockMvc.perform(request)
        .andExpect(status().isOk())
        .andReturn();
    return support.readJson(result);
  }
}
