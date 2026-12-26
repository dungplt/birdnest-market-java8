package com.birdnest.market.product;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.entity.Role;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.common.ApiTestSupport;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.Instant;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Helpers for product tests: sellers made through the API, and user rows made in the database. */
@Component
public class ProductTestSupport {

  private static final String PASSWORD = "Password#123";
  private static final String PASSWORD_HASH = "not-a-real-hash";
  private static final String BUSINESS_NAME = "Nest Shop";
  private static final String NOTE = "";
  private static final String FULL_NAME = "Seller Test";
  private static final String ADDRESS = "1 Test Street";
  private static final String SUBMIT_PATH = "/api/seller-requests";
  private static final String APPROVE_PATH = "/api/admin/seller-requests/{id}/approve";
  private static final String ME_PATH = "/api/accounts/me";

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final ObjectMapper objectMapper;
  private final AppUserRepository users;

  /**
   * Creates the helper.
   *
   * @param mockMvc the MockMvc of the test context
   * @param support the API test helper
   * @param objectMapper the JSON mapper
   * @param users data access for users
   */
  public ProductTestSupport(MockMvc mockMvc, ApiTestSupport support, ObjectMapper objectMapper,
      AppUserRepository users) {
    this.mockMvc = mockMvc;
    this.support = support;
    this.objectMapper = objectMapper;
    this.users = users;
  }

  /**
   * Registers a user with a new phone and logs in.
   *
   * @return the access token
   * @throws Exception when a request fails
   */
  public String newUserToken() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, PASSWORD);
    return support.login(phone, PASSWORD).get("accessToken").asText();
  }

  /**
   * Returns the user ID of an access token.
   *
   * @param token the access token
   * @return the user ID
   * @throws Exception when a request fails
   */
  public long userId(String token) throws Exception {
    MvcResult result = mockMvc.perform(get(ME_PATH)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(token)))
        .andExpect(status().isOk())
        .andReturn();
    return support.readJson(result).get("id").asLong();
  }

  /**
   * Makes a new user a seller through the API: a seller request, then an approval by the seed
   * admin.
   *
   * @return the access token of the new seller
   * @throws Exception when a request fails
   */
  public String newSellerToken() throws Exception {
    return newSellerToken(BUSINESS_NAME);
  }

  /**
   * Makes a new seller as {@link #newSellerToken()}, with its own business name.
   *
   * @param businessName the business name of the seller request
   * @return the access token of the new seller
   * @throws Exception when a request fails
   */
  public String newSellerToken(String businessName) throws Exception {
    String token = newUserToken();
    ObjectNode body = objectMapper.createObjectNode()
        .put("businessName", businessName)
        .put("note", NOTE);
    MvcResult submitted = mockMvc.perform(post(SUBMIT_PATH)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(token))
            .contentType(MediaType.APPLICATION_JSON)
            .content(body.toString()))
        .andExpect(status().isCreated())
        .andReturn();
    long requestId = support.readJson(submitted).get("id").asLong();
    mockMvc.perform(post(APPROVE_PATH, requestId)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(adminToken())))
        .andExpect(status().isOk());
    return token;
  }

  /**
   * Returns the access token of the seed ADMIN.
   *
   * @return the access token
   * @throws Exception when the login fails
   */
  public String adminToken() throws Exception {
    return support.loginAsSeedAdmin().get("accessToken").asText();
  }

  /**
   * Saves a user row in the database, with or without the seller flag. The row has no token.
   *
   * @param seller true to set the seller flag
   * @return the user ID
   */
  public long saveUser(boolean seller) {
    Instant now = Instant.now();
    AppUser user = new AppUser();
    user.setPhone(support.plus84(support.nextPhone()));
    user.setPasswordHash(PASSWORD_HASH);
    user.setFullName(FULL_NAME);
    user.setDefaultAddress(ADDRESS);
    user.setRole(Role.USER);
    user.setSeller(seller);
    user.setCreatedAt(now);
    user.setUpdatedAt(now);
    return users.save(user).getId();
  }
}
