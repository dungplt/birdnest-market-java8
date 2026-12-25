package com.birdnest.market.account;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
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
 * Flow test of flow 3: submit, reject, apply again, approve, and revoke. It checks the row and
 * the seller flag after each step.
 */
class SellerFlowTest extends PostgresTestBase {

  private static final String PASSWORD = "Password#123";
  private static final String BUSINESS_NAME = "Nest Shop";
  private static final String NOTE = "Sells bird nests";
  private static final String REASON = "Missing license";
  private static final String PENDING = "PENDING";
  private static final String APPROVED = "APPROVED";
  private static final String REJECTED = "REJECTED";
  private static final String SUBMIT_PATH = "/api/seller-requests";
  private static final String ME_PATH = "/api/accounts/me";
  private static final String ADMIN_REQUESTS_PATH = "/api/admin/seller-requests";
  private static final String APPROVE_PATH = ADMIN_REQUESTS_PATH + "/{id}/approve";
  private static final String REJECT_PATH = ADMIN_REQUESTS_PATH + "/{id}/reject";
  private static final String REVOKE_PATH = "/api/admin/users/{id}/seller/revoke";
  private static final String REVOKE_BODY = "{\"reason\":\"Test revoke\"}";
  private static final String PAGE_PARAM = "page";
  private static final String SIZE_PARAM = "size";
  private static final String STATUS_PARAM = "status";
  private static final int FIRST_PAGE = 0;
  private static final int SCAN_PAGE_SIZE = ValidationLimits.PAGE_SIZE_MAX;

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final MutableClock clock;
  private final ObjectMapper objectMapper;
  private final SellerRequestRepository requests;
  private final AppUserRepository users;

  @Autowired
  SellerFlowTest(MockMvc mockMvc, ApiTestSupport support, MutableClock clock,
      ObjectMapper objectMapper, SellerRequestRepository requests, AppUserRepository users) {
    this.mockMvc = mockMvc;
    this.support = support;
    this.clock = clock;
    this.objectMapper = objectMapper;
    this.requests = requests;
    this.users = users;
  }

  @BeforeEach
  void resetClock() {
    clock.reset();
  }

  @Test
  void sellerRequestRejectApplyApproveRevokeFlow() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, PASSWORD);
    String userToken = support.login(phone, PASSWORD).get("accessToken").asText();
    long userId = meBody(userToken).get("id").asLong();
    final String adminToken = support.loginAsSeedAdmin().get("accessToken").asText();

    // 1. The user submits a request: 201 PENDING, and one PENDING row in the database.
    MvcResult first = submit(userToken)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value(PENDING))
        .andReturn();
    long firstId = idOf(first);
    assertEquals(SellerRequestStatus.PENDING, rowOf(firstId).getStatus());
    assertEquals(userId, rowOf(firstId).getUserId().longValue());

    // 2. A second request while one is pending: 409 SEL-001.
    submit(userToken)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("SEL-001"));

    // 3. The admin lists PENDING requests: the request is in the list.
    assertNotNull(findRequest(PENDING, PENDING, firstId));

    // 4. The admin rejects it: 200 REJECTED with the reason, and the row shows the reviewer.
    reject(adminToken, firstId)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value(REJECTED))
        .andExpect(jsonPath("$.rejectReason").value(REASON));
    assertEquals(SellerRequestStatus.REJECTED, rowOf(firstId).getStatus());
    long adminId = meBody(adminToken).get("id").asLong();
    assertEquals(adminId, rowOf(firstId).getReviewedBy().longValue());
    assertEquals(false, userOf(userId).isSeller());

    // 5. The user applies again: 201 PENDING, with a new ID.
    MvcResult second = submit(userToken)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value(PENDING))
        .andReturn();
    long secondId = support.readJson(second).get("id").asLong();
    assertNotEquals(firstId, secondId);

    // 6. The admin approves it: 200 APPROVED, and the user is a seller.
    approve(adminToken, secondId)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value(APPROVED));
    assertEquals(SellerRequestStatus.APPROVED, rowOf(secondId).getStatus());
    assertTrue(userOf(userId).isSeller());
    assertEquals(true, meBody(userToken).get("seller").asBoolean());

    // 7. The admin revokes the seller flag: 200 with seller false. The APPROVED row stays.
    revoke(adminToken, userId)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.seller").value(false));
    assertEquals(false, userOf(userId).isSeller());
    assertEquals(SellerRequestStatus.APPROVED, rowOf(secondId).getStatus());
    assertEquals(false, meBody(userToken).get("seller").asBoolean());
  }

  private long idOf(MvcResult result) throws Exception {
    return support.readJson(result).get("id").asLong();
  }

  private SellerRequest rowOf(long requestId) {
    return requests.findById(requestId).orElseThrow(IllegalStateException::new);
  }

  private AppUser userOf(long userId) {
    return users.findById(userId).orElseThrow(IllegalStateException::new);
  }

  private JsonNode meBody(String token) throws Exception {
    MvcResult result = mockMvc.perform(get(ME_PATH)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(token)))
        .andExpect(status().isOk())
        .andReturn();
    return support.readJson(result);
  }

  private ResultActions submit(String token) throws Exception {
    ObjectNode body = objectMapper.createObjectNode()
        .put("businessName", BUSINESS_NAME)
        .put("note", NOTE);
    return mockMvc.perform(post(SUBMIT_PATH)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(token))
        .contentType(MediaType.APPLICATION_JSON)
        .content(body.toString()));
  }

  private ResultActions approve(String adminToken, long requestId) throws Exception {
    return mockMvc.perform(post(APPROVE_PATH, requestId)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(adminToken)));
  }

  private ResultActions reject(String adminToken, long requestId) throws Exception {
    ObjectNode body = objectMapper.createObjectNode().put("reason", REASON);
    return mockMvc.perform(post(REJECT_PATH, requestId)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(adminToken))
        .contentType(MediaType.APPLICATION_JSON)
        .content(body.toString()));
  }

  private ResultActions revoke(String adminToken, long userId) throws Exception {
    return mockMvc.perform(post(REVOKE_PATH, userId)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(adminToken))
        .contentType(MediaType.APPLICATION_JSON)
        .content(REVOKE_BODY));
  }

  /**
   * Finds one request in the admin list. It reads the pages in order, because other tests leave
   * rows behind. Every row it reads must have the expected status.
   *
   * @return the item, or null when the request is not in the list
   */
  private JsonNode findRequest(String statusFilter, String expectedStatus, long requestId)
      throws Exception {
    String adminToken = support.loginAsSeedAdmin().get("accessToken").asText();
    int totalPages = 1;
    for (int page = FIRST_PAGE; page < totalPages; page++) {
      JsonNode body = listPage(adminToken, statusFilter, page);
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

  private JsonNode listPage(String adminToken, String statusFilter, int page) throws Exception {
    MockHttpServletRequestBuilder request = get(ADMIN_REQUESTS_PATH)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(adminToken))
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
