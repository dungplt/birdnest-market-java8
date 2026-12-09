package com.birdnest.market.common;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Helpers for API tests: unique phones, registration, login, bearer header, and admins. */
@Component
public class ApiTestSupport {

  /** Shared by all contexts in one JVM, so phones stay unique across test classes. */
  private static final AtomicLong PHONE_COUNTER = new AtomicLong();
  private static final long PHONE_SUFFIX_LIMIT = 100000000L;
  // 08, not 09: the dev seed admin has 0900000001, and counter value 1 would collide with it.
  private static final String LOCAL_MOBILE_PREFIX = "08";
  private static final String LOCAL_ZERO = "0";
  private static final String COUNTRY_PREFIX = "+84";
  private static final String BEARER_PREFIX = "Bearer ";
  private static final String ROLE_ADMIN = "ADMIN";
  private static final String SEED_PHONE = "+84900000001";
  private static final String SEED_PASSWORD = "Admin#12345";
  private static final String TEST_PASSWORD = "Password#123";
  private static final String TEST_FULL_NAME = "Test User";
  private static final String TEST_ADDRESS = "1 Test Street";
  private static final String REGISTER_PATH = "/api/accounts/register";
  private static final String LOGIN_PATH = "/api/auth/login";
  private static final String ADMIN_ROLE_PATH = "/api/admin/users/{id}/role";

  private final MockMvc mockMvc;
  private final ObjectMapper objectMapper;

  /**
   * Creates the helper.
   *
   * @param mockMvc the MockMvc of the test context
   * @param objectMapper the JSON mapper
   */
  public ApiTestSupport(MockMvc mockMvc, ObjectMapper objectMapper) {
    this.mockMvc = mockMvc;
    this.objectMapper = objectMapper;
  }

  /**
   * Returns a phone that no other test has used, in the local form {@code 09xxxxxxxx}.
   *
   * @return the phone
   */
  public String nextPhone() {
    long suffix = PHONE_COUNTER.incrementAndGet() % PHONE_SUFFIX_LIMIT;
    return LOCAL_MOBILE_PREFIX + String.format("%08d", suffix);
  }

  /**
   * Converts a local phone to the {@code +84} form. A phone already in that form is returned as is.
   *
   * @param phone the phone
   * @return the phone in the {@code +84} form
   */
  public String plus84(String phone) {
    if (phone.startsWith(LOCAL_ZERO)) {
      return COUNTRY_PREFIX + phone.substring(1);
    }
    return phone;
  }

  /**
   * Registers a user with a default name and address. Expects 201.
   *
   * @param phone the phone
   * @param password the password
   * @return the profile body
   * @throws Exception when the request fails
   */
  public JsonNode register(String phone, String password) throws Exception {
    ObjectNode body = objectMapper.createObjectNode()
        .put("phone", phone)
        .put("password", password)
        .put("fullName", TEST_FULL_NAME)
        .put("defaultAddress", TEST_ADDRESS);
    MvcResult result = mockMvc.perform(post(REGISTER_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body.toString()))
        .andExpect(status().isCreated())
        .andReturn();
    return readJson(result);
  }

  /**
   * Logs in. Expects 200.
   *
   * @param phone the phone
   * @param password the password
   * @return the token body, with accessToken and refreshToken
   * @throws Exception when the request fails
   */
  public JsonNode login(String phone, String password) throws Exception {
    ObjectNode body = objectMapper.createObjectNode()
        .put("phone", phone)
        .put("password", password);
    MvcResult result = mockMvc.perform(post(LOGIN_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body.toString()))
        .andExpect(status().isOk())
        .andReturn();
    return readJson(result);
  }

  /**
   * Logs in as the seed ADMIN of the dev profile.
   *
   * @return the token body
   * @throws Exception when the request fails
   */
  public JsonNode loginAsSeedAdmin() throws Exception {
    return login(SEED_PHONE, SEED_PASSWORD);
  }

  /**
   * Creates an ADMIN. It registers a user, then the seed ADMIN gives it the role ADMIN, then
   * the new ADMIN logs in so its token holds the role.
   *
   * @return the token body of the new ADMIN
   * @throws Exception when a request fails
   */
  public JsonNode createAdmin() throws Exception {
    String phone = nextPhone();
    JsonNode user = register(phone, TEST_PASSWORD);
    String seedToken = loginAsSeedAdmin().get("accessToken").asText();
    ObjectNode body = objectMapper.createObjectNode().put("role", ROLE_ADMIN);
    mockMvc.perform(put(ADMIN_ROLE_PATH, user.get("id").asLong())
            .header(HttpHeaders.AUTHORIZATION, bearer(seedToken))
            .contentType(MediaType.APPLICATION_JSON)
            .content(body.toString()))
        .andExpect(status().isOk());
    return login(phone, TEST_PASSWORD);
  }

  /**
   * Returns the Authorization header value for an access token.
   *
   * @param accessToken the access token
   * @return the value, such as {@code Bearer ...}
   */
  public String bearer(String accessToken) {
    return BEARER_PREFIX + accessToken;
  }

  /**
   * Reads the body of a response as JSON.
   *
   * @param result the result of a request
   * @return the JSON tree
   * @throws IOException when the body is not JSON
   */
  public JsonNode readJson(MvcResult result) throws IOException {
    return objectMapper.readTree(result.getResponse().getContentAsString());
  }
}
