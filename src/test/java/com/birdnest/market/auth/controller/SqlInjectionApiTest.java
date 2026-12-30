package com.birdnest.market.auth.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.listing.ListingTestSupport;
import com.birdnest.market.order.CartTestSupport;
import com.birdnest.market.order.CheckoutTestSupport;
import com.birdnest.market.order.OrderTestSupport;
import com.birdnest.market.product.ProductTestSupport;
import com.birdnest.market.product.entity.ProductCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.web.firewall.RequestRejectedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/**
 * API tests that send SQL injection text to each text input of the auth and account endpoints.
 * Every injected text must be rejected, or stored as plain data, and the tables must stay intact.
 */
class SqlInjectionApiTest extends PostgresTestBase {

  private static final String LOGIN_PATH = "/api/auth/login";
  private static final String FORGOT_PATH = "/api/auth/forgot-password";
  private static final String RESET_PATH = "/api/auth/reset-password";
  private static final String REGISTER_PATH = "/api/accounts/register";
  private static final String SEED_PHONE = "+84900000001";
  private static final String SEED_PASSWORD = "Admin#12345";
  private static final String TEST_PASSWORD = "Password#123";
  private static final String NEW_PASSWORD = "NewPassword#456";
  private static final String INJECTED_TEXT = "Robert'); DROP TABLE app_user; --";
  private static final String PHONE_INJECTION_AFTER_SEED = "+84900000001' OR '1'='1";
  private static final String PAYLOAD_OR_QUOTED = "' OR '1'='1";
  private static final String PAYLOAD_OR_COMMENT = "x' OR 1=1 --";
  private static final String PAYLOAD_DROP_TABLE = "'; DROP TABLE app_user; --";
  private static final String PAYLOAD_DOUBLE_QUOTE = "\" OR \"\"=\"";
  private static final String PAYLOAD_ADMIN_COMMENT = "admin'--";
  private static final String[] PAYLOADS = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
    PAYLOAD_DOUBLE_QUOTE,
    PAYLOAD_ADMIN_COMMENT,
  };
  private static final String JSON_CODE = "$.code";
  private static final String JSON_ACCESS_TOKEN = "$.accessToken";
  private static final String JSON_REFRESH_TOKEN = "$.refreshToken";
  private static final String JSON_FULL_NAME = "$.fullName";
  private static final String JSON_DEFAULT_ADDRESS = "$.defaultAddress";
  private static final String CODE_AUTH_003 = "AUTH-003";
  private static final String CODE_COM_001 = "COM-001";
  private static final String COLUMN_FULL_NAME = "full_name";
  private static final String COLUMN_DEFAULT_ADDRESS = "default_address";
  private static final String COUNT_USERS_SQL = "SELECT count(*) FROM app_user";
  private static final String ROW_SQL =
      "SELECT full_name, default_address FROM app_user WHERE phone = ?";
  private static final long MIN_USER_COUNT = 1L;
  private static final String RESET_CODE = "123456";
  private static final String TEST_FULL_NAME = "Test User";
  private static final String TEST_ADDRESS = "1 Test Street";
  private static final String PHONE_QUOTE_PATTERN = "%'%";
  private static final String COUNT_QUOTED_PHONES_SQL =
      "SELECT count(*) FROM app_user WHERE phone LIKE ?";
  private static final String ME_PATH = "/api/accounts/me";
  private static final String ME_PASSWORD_PATH = "/api/accounts/me/password";
  private static final String SELLER_REQUEST_PATH = "/api/seller-requests";
  private static final String ADMIN_SELLER_REQUEST_PATH = "/api/admin/seller-requests/";
  private static final String ADMIN_USERS_PATH = "/api/admin/users/";
  private static final String REVOKE_SUFFIX = "/seller/revoke";
  private static final String NOTIFICATIONS_PATH = "/api/notifications";
  private static final String REJECT_SUFFIX = "/reject";
  private static final String FIELD_ID = "id";
  private static final String FIELD_ACCESS_TOKEN = "accessToken";
  private static final String JSON_BUSINESS_NAME = "$.businessName";
  private static final String JSON_NOTE = "$.note";
  private static final String JSON_REJECT_REASON = "$.rejectReason";
  private static final String STOCK_PATH = "/api/seller/stock/{productCode}";
  private static final String PRICE_PATH = "/api/seller/prices/{productCode}";
  private static final String SETTINGS_PATH = "/api/admin/settings";
  private static final String RAW_NEST = "RAW_NEST";
  private static final String CODE_PRD_001 = "PRD-001";
  private static final String CODE_COM_002 = "COM-002";
  private static final String CODE_SET_001 = "SET-001";
  private static final String PRODUCT_COUNT_SQL = "SELECT count(*) FROM product";
  private static final String SETTING_COUNT_SQL = "SELECT count(*) FROM platform_setting";
  private static final long PRODUCT_SEED_MIN = 2L;
  private static final long SETTING_SEED_COUNT = 6L;
  private static final long MINIMUM_PRICE = 1800000L;
  private static final String LOCATION_PATH = "/api/seller/location";
  private static final String STORE_PATH = "/api/stores/{sellerId}";
  private static final String LIST_PATH = "/api/listings";
  private static final String PARAM_Q = "q";
  private static final String PARAM_SORT = "sort";
  private static final String PARAM_PROVINCE_CODE = "provinceCode";
  private static final String JSON_TOTAL = "$.totalElements";
  private static final String LISTING_DETAIL_PATH = "/api/listings/{id}";
  private static final String SELLER_LISTING_PATH = "/api/seller/listings/{id}";
  private static final String SELLER_LISTING_ACTIVE_PATH = "/api/seller/listings/{id}/active";
  private static final String COMMUNES_PATH = "/api/locations/provinces/{code}/communes";
  private static final String PARAM_PRODUCT_CODE = "productCode";
  private static final String PROVINCE_CODE = "01";
  private static final String COMMUNE_CODE = "00004";
  private static final String TEST_TITLE = "Fresh nest";
  private static final String TEST_DESCRIPTION = "Fresh";
  private static final String JSON_TITLE = "$.title";
  private static final String JSON_DESCRIPTION = "$.description";
  private static final String CODE_LOC_001 = "LOC-001";
  private static final String COLUMN_TITLE = "title";
  private static final String COLUMN_DESCRIPTION = "description";
  private static final String LISTING_ROW_SQL =
      "SELECT title, description FROM listing WHERE id = ?";
  private static final String COUNT_LISTINGS_OF_SELLER_SQL =
      "SELECT count(*) FROM listing WHERE seller_id = ?";
  private static final String PROVINCE_COUNT_SQL = "SELECT count(*) FROM province";
  private static final String COMMUNE_COUNT_SQL = "SELECT count(*) FROM commune";
  private static final String LISTING_COUNT_SQL = "SELECT count(*) FROM listing";
  private static final long PROVINCE_SEED_COUNT = 34L;
  private static final long COMMUNE_SEED_COUNT = 3321L;
  private static final String ORDERS_PATH = "/api/orders";
  private static final String SELLER_ORDERS_PATH = "/api/seller/orders";
  private static final String SELLER_CONFIRM_ACTION = "confirm";
  private static final String ORDER_POST_GRAMS = "500";
  private static final String ORDER_LINE_GRAMS = "300";
  private static final long CART_GRAMS = 300L;
  private static final String ORDER_FIELD_DELIVERY_ADDRESS = "deliveryAddress";
  private static final String ORDER_FIELD_PHONE = "phone";
  private static final String ORDER_FIELD_PAYMENT_METHOD = "paymentMethod";
  private static final String ORDER_STATUS_CONFIRMED = "SELLER_CONFIRMED";
  private static final String JSON_FIRST_ORDER_DELIVERY_ADDRESS = "$.orders[0].deliveryAddress";
  private static final String JSON_ORDER_STATUS = "$.status";
  private static final String PARAM_STATUS = "status";
  private static final String COUNT_ORDERS_SQL = "SELECT count(*) FROM customer_order";
  private static final String DELIVERY_ADDRESS_SQL =
      "SELECT delivery_address FROM customer_order WHERE id = ?";

  private static final String TAGS_PATH = "/api/admin/tags";
  private static final String TAG_PATH = "/api/admin/tags/{code}";
  private static final String CODE_TAG_001 = "TAG-001";
  private static final String COUNT_TAGS_SQL = "SELECT count(*) FROM tag";
  private static final String TAG_NAMES_SQL =
      "SELECT name_vi || '|' || name_en FROM tag WHERE code = ?";

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final ObjectMapper objectMapper;
  private final JdbcTemplate jdbcTemplate;
  private final ProductTestSupport products;
  private final ListingTestSupport listings;
  private final OrderTestSupport orders;
  private final CartTestSupport cart;
  private final CheckoutTestSupport checkout;

  @Autowired
  SqlInjectionApiTest(MockMvc mockMvc, ApiTestSupport support, ObjectMapper objectMapper,
      JdbcTemplate jdbcTemplate, ProductTestSupport products, ListingTestSupport listings,
      OrderTestSupport orders, CartTestSupport cart, CheckoutTestSupport checkout) {
    this.mockMvc = mockMvc;
    this.support = support;
    this.objectMapper = objectMapper;
    this.jdbcTemplate = jdbcTemplate;
    this.products = products;
    this.listings = listings;
    this.orders = orders;
    this.cart = cart;
    this.checkout = checkout;
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
    PAYLOAD_DOUBLE_QUOTE,
    PAYLOAD_ADMIN_COMMENT,
  })
  void loginRejectsSqlInjectionInPassword(String payload) throws Exception {
    postJson(LOGIN_PATH, loginBody(SEED_PHONE, payload))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath(JSON_CODE).value(CODE_AUTH_003))
        .andExpect(jsonPath(JSON_ACCESS_TOKEN).doesNotExist())
        .andExpect(jsonPath(JSON_REFRESH_TOKEN).doesNotExist());

    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    postJson(LOGIN_PATH, loginBody(phone, payload))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath(JSON_CODE).value(CODE_AUTH_003))
        .andExpect(jsonPath(JSON_ACCESS_TOKEN).doesNotExist())
        .andExpect(jsonPath(JSON_REFRESH_TOKEN).doesNotExist());
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
    PAYLOAD_DOUBLE_QUOTE,
    PAYLOAD_ADMIN_COMMENT,
    PHONE_INJECTION_AFTER_SEED,
  })
  void loginRejectsSqlInjectionInPhone(String phone) throws Exception {
    postJson(LOGIN_PATH, loginBody(phone, TEST_PASSWORD))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_COM_001));
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
    PAYLOAD_DOUBLE_QUOTE,
    PAYLOAD_ADMIN_COMMENT,
    PHONE_INJECTION_AFTER_SEED,
  })
  void forgotPasswordRejectsSqlInjectionInPhone(String phone) throws Exception {
    postJson(FORGOT_PATH, phoneBody(phone))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_COM_001));
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
    PAYLOAD_DOUBLE_QUOTE,
    PAYLOAD_ADMIN_COMMENT,
  })
  void resetPasswordRejectsSqlInjectionInCode(String payload) throws Exception {
    postJson(RESET_PATH, resetBody(support.nextPhone(), payload, NEW_PASSWORD))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_COM_001));
  }

  @Test
  void registerStoresSqlInjectionTextAsPlainData() throws Exception {
    String phone = support.nextPhone();
    ObjectNode body = objectMapper.createObjectNode()
        .put("phone", phone)
        .put("password", TEST_PASSWORD)
        .put("fullName", INJECTED_TEXT)
        .put("defaultAddress", INJECTED_TEXT);
    postJson(REGISTER_PATH, body)
        .andExpect(status().isCreated())
        .andExpect(jsonPath(JSON_FULL_NAME).value(INJECTED_TEXT))
        .andExpect(jsonPath(JSON_DEFAULT_ADDRESS).value(INJECTED_TEXT));

    Map<String, Object> row = jdbcTemplate.queryForMap(ROW_SQL, support.plus84(phone));
    assertEquals(INJECTED_TEXT, row.get(COLUMN_FULL_NAME));
    assertEquals(INJECTED_TEXT, row.get(COLUMN_DEFAULT_ADDRESS));
  }

  @Test
  void tablesAndSeedAdminSurviveInjectionAttempts() throws Exception {
    for (String payload : PAYLOADS) {
      postJson(LOGIN_PATH, loginBody(SEED_PHONE, payload))
          .andExpect(status().isUnauthorized());
    }

    Long count = jdbcTemplate.queryForObject(COUNT_USERS_SQL, Long.class);
    assertTrue(count >= MIN_USER_COUNT);

    mockMvc.perform(post(LOGIN_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .content(loginBody(SEED_PHONE, SEED_PASSWORD).toString()))
        .andExpect(status().isOk());
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
    PAYLOAD_DOUBLE_QUOTE,
    PAYLOAD_ADMIN_COMMENT,
    PHONE_INJECTION_AFTER_SEED,
  })
  void registerRejectsSqlInjectionInPhone(String phone) throws Exception {
    postJson(REGISTER_PATH, registerBody(phone, TEST_PASSWORD))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_COM_001));

    Long count = jdbcTemplate.queryForObject(
        COUNT_QUOTED_PHONES_SQL, Long.class, PHONE_QUOTE_PATTERN);
    assertEquals(0L, count.longValue());
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
    PAYLOAD_DOUBLE_QUOTE,
    PAYLOAD_ADMIN_COMMENT,
  })
  void registerAcceptsSqlInjectionTextInPasswordAsData(String payload) throws Exception {
    String phone = support.nextPhone();
    postJson(REGISTER_PATH, registerBody(phone, payload))
        .andExpect(status().isCreated());
    postJson(LOGIN_PATH, loginBody(phone, payload))
        .andExpect(status().isOk())
        .andExpect(jsonPath(JSON_ACCESS_TOKEN).exists());

    String otherPhone = support.nextPhone();
    support.register(otherPhone, TEST_PASSWORD);
    postJson(LOGIN_PATH, loginBody(otherPhone, payload))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath(JSON_CODE).value(CODE_AUTH_003));
    postJson(LOGIN_PATH, loginBody(otherPhone, TEST_PASSWORD))
        .andExpect(status().isOk());

    Long count = jdbcTemplate.queryForObject(COUNT_USERS_SQL, Long.class);
    assertTrue(count >= MIN_USER_COUNT);
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
    PAYLOAD_DOUBLE_QUOTE,
    PAYLOAD_ADMIN_COMMENT,
    PHONE_INJECTION_AFTER_SEED,
  })
  void resetPasswordRejectsSqlInjectionInPhone(String phone) throws Exception {
    postJson(RESET_PATH, resetBody(phone, RESET_CODE, NEW_PASSWORD))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_COM_001));
  }

  @Test
  void authenticatedTextFieldsStoreSqlInjectionAsPlainData() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, TEST_PASSWORD);
    String accessToken = support.login(phone, TEST_PASSWORD).get(FIELD_ACCESS_TOKEN).asText();

    ObjectNode profile = objectMapper.createObjectNode()
        .put("fullName", INJECTED_TEXT)
        .put("defaultAddress", INJECTED_TEXT);
    putJsonAs(ME_PATH, accessToken, profile)
        .andExpect(status().isOk())
        .andExpect(jsonPath(JSON_FULL_NAME).value(INJECTED_TEXT))
        .andExpect(jsonPath(JSON_DEFAULT_ADDRESS).value(INJECTED_TEXT));
    Map<String, Object> row = jdbcTemplate.queryForMap(ROW_SQL, support.plus84(phone));
    assertEquals(INJECTED_TEXT, row.get(COLUMN_FULL_NAME));
    assertEquals(INJECTED_TEXT, row.get(COLUMN_DEFAULT_ADDRESS));

    ObjectNode seller = objectMapper.createObjectNode()
        .put("businessName", INJECTED_TEXT)
        .put("note", INJECTED_TEXT);
    MvcResult sellerResult = postJsonAs(SELLER_REQUEST_PATH, accessToken, seller)
        .andExpect(status().isCreated())
        .andExpect(jsonPath(JSON_BUSINESS_NAME).value(INJECTED_TEXT))
        .andExpect(jsonPath(JSON_NOTE).value(INJECTED_TEXT))
        .andReturn();
    long requestId = support.readJson(sellerResult).get(FIELD_ID).asLong();

    ObjectNode passwordChange = objectMapper.createObjectNode()
        .put("oldPassword", TEST_PASSWORD)
        .put("newPassword", INJECTED_TEXT);
    putJsonAs(ME_PASSWORD_PATH, accessToken, passwordChange)
        .andExpect(status().isNoContent());
    support.login(phone, INJECTED_TEXT);

    String adminToken = support.loginAsSeedAdmin().get(FIELD_ACCESS_TOKEN).asText();
    ObjectNode reject = objectMapper.createObjectNode().put("reason", INJECTED_TEXT);
    postJsonAs(ADMIN_SELLER_REQUEST_PATH + requestId + REJECT_SUFFIX, adminToken, reject)
        .andExpect(status().isOk())
        .andExpect(jsonPath(JSON_REJECT_REASON).value(INJECTED_TEXT));

    Long count = jdbcTemplate.queryForObject(COUNT_USERS_SQL, Long.class);
    assertTrue(count >= MIN_USER_COUNT);
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DOUBLE_QUOTE,
    PAYLOAD_ADMIN_COMMENT,
  })
  void stockProductCodeWithSqlInjectionIsUnknownProduct(String payload) throws Exception {
    String token = products.newSellerToken();
    ObjectNode body = objectMapper.createObjectNode().put("amount", 1).put("unit", "KG");
    putPathAs(STOCK_PATH, payload, token, body)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath(JSON_CODE).value(CODE_PRD_001));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DOUBLE_QUOTE,
    PAYLOAD_ADMIN_COMMENT,
  })
  void priceProductCodeWithSqlInjectionIsUnknownProduct(String payload) throws Exception {
    String token = products.newSellerToken();
    ObjectNode body = objectMapper.createObjectNode().put("pricePer100g", MINIMUM_PRICE);
    putPathAs(PRICE_PATH, payload, token, body)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath(JSON_CODE).value(CODE_PRD_001));
    assertTablesIntact();
  }

  @Test
  void productCodeWithSemicolonIsRejectedByFirewall() throws Exception {
    String token = products.newSellerToken();
    ObjectNode stock = objectMapper.createObjectNode().put("amount", 1).put("unit", "KG");
    ObjectNode price = objectMapper.createObjectNode().put("pricePer100g", MINIMUM_PRICE);
    assertThrows(RequestRejectedException.class,
        () -> putPathAs(STOCK_PATH, PAYLOAD_DROP_TABLE, token, stock));
    assertThrows(RequestRejectedException.class,
        () -> putPathAs(PRICE_PATH, PAYLOAD_DROP_TABLE, token, price));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
    PAYLOAD_DOUBLE_QUOTE,
    PAYLOAD_ADMIN_COMMENT,
  })
  void stockUnitWithSqlInjectionIsUnknownUnit(String payload) throws Exception {
    String token = products.newSellerToken();
    ObjectNode body = objectMapper.createObjectNode().put("amount", 1).put("unit", payload);
    putPathAs(STOCK_PATH, RAW_NEST, token, body)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_COM_002));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
    PAYLOAD_DOUBLE_QUOTE,
    PAYLOAD_ADMIN_COMMENT,
  })
  void settingKeyWithSqlInjectionIsUnknownKey(String payload) throws Exception {
    String token = products.adminToken();
    ObjectNode item = objectMapper.createObjectNode().put("key", payload).put("value", 1);
    ObjectNode body = objectMapper.createObjectNode();
    body.putArray("items").add(item);
    mockMvc.perform(put(SETTINGS_PATH)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(token))
            .contentType(MediaType.APPLICATION_JSON)
            .content(body.toString()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath(JSON_CODE).value(CODE_SET_001));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
  })
  void listingTitleStoresSqlInjectionAsPlainData(String payload) throws Exception {
    String token = listings.sellerWithLocation();
    MvcResult created = listings.create(token, postBody(payload, TEST_DESCRIPTION, RAW_NEST)
            .toString())
        .andExpect(status().isCreated())
        .andExpect(jsonPath(JSON_TITLE).value(payload))
        .andReturn();
    long id = support.readJson(created).get(FIELD_ID).asLong();

    Map<String, Object> row = jdbcTemplate.queryForMap(LISTING_ROW_SQL, id);
    assertEquals(payload, row.get(COLUMN_TITLE));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
  })
  void listingDescriptionStoresSqlInjectionAsPlainData(String payload) throws Exception {
    String token = listings.sellerWithLocation();
    MvcResult created = listings.create(token, postBody(TEST_TITLE, payload, RAW_NEST)
            .toString())
        .andExpect(status().isCreated())
        .andExpect(jsonPath(JSON_DESCRIPTION).value(payload))
        .andReturn();
    long id = support.readJson(created).get(FIELD_ID).asLong();

    Map<String, Object> row = jdbcTemplate.queryForMap(LISTING_ROW_SQL, id);
    assertEquals(payload, row.get(COLUMN_DESCRIPTION));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
  })
  void listingLineProductCodeWithSqlInjectionIsUnknownProduct(String payload) throws Exception {
    String token = listings.sellerWithLocation();
    long sellerId = products.userId(token);
    listings.create(token, postBody(TEST_TITLE, TEST_DESCRIPTION, payload).toString())
        .andExpect(status().isNotFound())
        .andExpect(jsonPath(JSON_CODE).value(CODE_PRD_001));

    Long count = jdbcTemplate.queryForObject(
        COUNT_LISTINGS_OF_SELLER_SQL, Long.class, sellerId);
    assertEquals(0L, count.longValue());
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
  })
  void storeProductCodeWithSqlInjectionIsUnknownProduct(String payload) throws Exception {
    long sellerId = listings.directSeller();
    mockMvc.perform(get(STORE_PATH, sellerId).param(PARAM_PRODUCT_CODE, payload))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath(JSON_CODE).value(CODE_PRD_001));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
  })
  void provinceCodePathWithSqlInjectionIsInvalidLocation(String payload) throws Exception {
    mockMvc.perform(get(COMMUNES_PATH, payload))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_LOC_001));
    assertTablesIntact();
  }

  @Test
  void provinceCodePathWithSemicolonIsRejectedByFirewall() throws Exception {
    assertThrows(RequestRejectedException.class,
        () -> mockMvc.perform(get(COMMUNES_PATH, PAYLOAD_DROP_TABLE)));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
  })
  void locationProvinceCodeWithSqlInjectionIsInvalidLocation(String payload) throws Exception {
    String token = products.newSellerToken();
    putLocation(token, payload, COMMUNE_CODE)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_LOC_001));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
  })
  void locationCommuneCodeWithSqlInjectionIsInvalidLocation(String payload) throws Exception {
    String token = products.newSellerToken();
    putLocation(token, PROVINCE_CODE, payload)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_LOC_001));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
  })
  void listingPathIdsWithSqlInjectionAreInvalid(String payload) throws Exception {
    String token = products.newSellerToken();
    mockMvc.perform(get(LISTING_DETAIL_PATH, payload))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_COM_001));
    mockMvc.perform(get(STORE_PATH, payload))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_COM_001));
    putPathAs(SELLER_LISTING_PATH, payload, token,
            postBody(TEST_TITLE, TEST_DESCRIPTION, RAW_NEST))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_COM_001));
    ObjectNode active = objectMapper.createObjectNode().put("active", true);
    putPathAs(SELLER_LISTING_ACTIVE_PATH, payload, token, active)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_COM_001));
    assertTablesIntact();
  }

  @Test
  void listingPathIdsWithSemicolonAreRejectedByFirewall() throws Exception {
    String token = products.newSellerToken();
    ObjectNode post = postBody(TEST_TITLE, TEST_DESCRIPTION, RAW_NEST);
    assertThrows(RequestRejectedException.class,
        () -> mockMvc.perform(get(LISTING_DETAIL_PATH, PAYLOAD_DROP_TABLE)));
    assertThrows(RequestRejectedException.class,
        () -> mockMvc.perform(get(STORE_PATH, PAYLOAD_DROP_TABLE)));
    assertThrows(RequestRejectedException.class,
        () -> putPathAs(SELLER_LISTING_PATH, PAYLOAD_DROP_TABLE, token, post));
    ObjectNode active = objectMapper.createObjectNode().put("active", true);
    assertThrows(RequestRejectedException.class,
        () -> putPathAs(SELLER_LISTING_ACTIVE_PATH, PAYLOAD_DROP_TABLE, token, active));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
  })
  void checkoutDeliveryAddressWithSqlInjectionIsStoredAsPlainData(String payload)
      throws Exception {
    OrderTestSupport.Post post = orders.newPost(ORDER_POST_GRAMS, null);
    OrderTestSupport.Buyer buyer = orders.newBuyer();
    orders.putCartItem(buyer, post, ProductCode.RAW_NEST, CART_GRAMS);
    long ordersBefore = count(COUNT_ORDERS_SQL);
    ResultActions checkedOut = checkout.checkout(buyer.token(),
        bodyWith(ORDER_FIELD_DELIVERY_ADDRESS, payload))
        .andExpect(status().isCreated())
        .andExpect(jsonPath(JSON_FIRST_ORDER_DELIVERY_ADDRESS).value(payload));
    long id = support.readJson(checkedOut.andReturn()).get("orders").get(0).get("id").asLong();

    assertEquals(payload, jdbcTemplate.queryForObject(DELIVERY_ADDRESS_SQL, String.class, id));
    assertEquals(ordersBefore + 1L, count(COUNT_ORDERS_SQL));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
  })
  void checkoutPhoneWithSqlInjectionIsRejected(String payload) throws Exception {
    OrderTestSupport.Post post = orders.newPost(ORDER_POST_GRAMS, null);
    OrderTestSupport.Buyer buyer = orders.newBuyer();
    orders.putCartItem(buyer, post, ProductCode.RAW_NEST, CART_GRAMS);
    long ordersBefore = count(COUNT_ORDERS_SQL);
    checkout.checkout(buyer.token(), bodyWith(ORDER_FIELD_PHONE, payload))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_COM_001));

    assertEquals(ordersBefore, count(COUNT_ORDERS_SQL));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
  })
  void checkoutPaymentMethodWithSqlInjectionIsRejected(String payload) throws Exception {
    OrderTestSupport.Post post = orders.newPost(ORDER_POST_GRAMS, null);
    OrderTestSupport.Buyer buyer = orders.newBuyer();
    orders.putCartItem(buyer, post, ProductCode.RAW_NEST, CART_GRAMS);
    long ordersBefore = count(COUNT_ORDERS_SQL);
    checkout.checkout(buyer.token(), bodyWith(ORDER_FIELD_PAYMENT_METHOD, payload))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_COM_001));

    assertEquals(ordersBefore, count(COUNT_ORDERS_SQL));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
  })
  void cartItemProductCodeWithSqlInjectionIsUnknownProduct(String payload) throws Exception {
    OrderTestSupport.Post post = orders.newPost(ORDER_POST_GRAMS, null);
    OrderTestSupport.Buyer buyer = orders.newBuyer();
    cart.putItem(buyer.token(),
            CartTestSupport.itemBody(post.listingId(), payload, CART_GRAMS, ""))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath(JSON_CODE).value(CODE_PRD_001));

    assertEquals(0, orders.cartItems(buyer.id()).size());
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
  })
  void cartItemPathProductCodeWithSqlInjectionIsUnknownProduct(String payload) throws Exception {
    OrderTestSupport.Post post = orders.newPost(ORDER_POST_GRAMS, null);
    OrderTestSupport.Buyer buyer = orders.newBuyer();
    cart.removeItem(buyer.token(), post.listingId(), payload)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath(JSON_CODE).value(CODE_PRD_001));

    assertTablesIntact();
  }

  @Test
  void cartItemPathProductCodeWithSemicolonIsRejectedByFirewall() throws Exception {
    OrderTestSupport.Post post = orders.newPost(ORDER_POST_GRAMS, null);
    OrderTestSupport.Buyer buyer = orders.newBuyer();
    assertThrows(RequestRejectedException.class,
        () -> cart.removeItem(buyer.token(), post.listingId(), PAYLOAD_DROP_TABLE));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
  })
  void buyerOrderListStatusWithSqlInjectionIsBadRequest(String payload) throws Exception {
    OrderTestSupport.Buyer buyer = orders.newBuyer();
    mockMvc.perform(get(ORDERS_PATH)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(buyer.token()))
            .param(PARAM_STATUS, payload))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_COM_001));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
  })
  void sellerOrderListStatusWithSqlInjectionIsBadRequest(String payload) throws Exception {
    String token = products.newSellerToken();
    mockMvc.perform(get(SELLER_ORDERS_PATH)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(token))
            .param(PARAM_STATUS, payload))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_COM_001));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
  })
  void shipTripLinkWithSqlInjectionIsBadRequestAndOrderStaysConfirmed(String payload)
      throws Exception {
    OrderTestSupport.Post post = orders.newPost(ORDER_POST_GRAMS, null);
    OrderTestSupport.Buyer buyer = orders.newBuyer();
    long orderId = orders.placeLine(buyer, post, ORDER_LINE_GRAMS);
    orders.sellerAction(post.sellerToken(), orderId, SELLER_CONFIRM_ACTION)
        .andExpect(status().isOk());

    orders.shipOrder(post.sellerToken(), orderId,
        "{\"tripLink\":\"" + payload + "\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_COM_001));

    orders.getOrder(buyer.token(), orderId)
        .andExpect(jsonPath(JSON_ORDER_STATUS).value(ORDER_STATUS_CONFIRMED));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
  })
  void revokeReasonWithSqlInjectionIsStoredAsPlainData(String payload) throws Exception {
    String sellerToken = products.newSellerToken();
    long sellerId = products.userId(sellerToken);
    ObjectNode revoke = objectMapper.createObjectNode().put("reason", payload);
    postJsonAs(ADMIN_USERS_PATH + sellerId + REVOKE_SUFFIX, products.adminToken(), revoke)
        .andExpect(status().isOk());

    mockMvc.perform(get(NOTIFICATIONS_PATH)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(sellerToken)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].reason").value(payload));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
  })
  void searchTextWithSqlInjectionIsPlainText(String payload) throws Exception {
    String token = listings.sellerWithLocation();
    String word = "w" + support.nextPhone() + System.nanoTime();
    listings.create(token, postBody(word, TEST_DESCRIPTION, RAW_NEST).toString())
        .andExpect(status().isCreated());

    mockMvc.perform(get(LIST_PATH).param(PARAM_Q, word + " " + payload))
        .andExpect(status().isOk())
        .andExpect(jsonPath(JSON_TOTAL).value(0));
    listings.create(token, postBody(word + " " + payload, TEST_DESCRIPTION, RAW_NEST).toString())
        .andExpect(status().isCreated());
    mockMvc.perform(get(LIST_PATH).param(PARAM_Q, word + " " + payload))
        .andExpect(status().isOk())
        .andExpect(jsonPath(JSON_TOTAL).value(1));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
  })
  void listProvinceCodeWithSqlInjectionIsInvalidLocation(String payload) throws Exception {
    mockMvc.perform(get(LIST_PATH).param(PARAM_PROVINCE_CODE, payload))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_LOC_001));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
  })
  void sortWithSqlInjectionIsBadRequest(String payload) throws Exception {
    long sellerId = listings.directSeller();
    mockMvc.perform(get(LIST_PATH).param(PARAM_SORT, payload))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_COM_001));
    mockMvc.perform(get(STORE_PATH, sellerId).param(PARAM_SORT, payload))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_COM_001));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
  })
  void listProductCodeWithSqlInjectionIsUnknownProduct(String payload) throws Exception {
    mockMvc.perform(get(LIST_PATH).param(PARAM_PRODUCT_CODE, payload))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath(JSON_CODE).value(CODE_PRD_001));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
  })
  void listingPhotoLinkWithSqlInjectionIsRejected(String payload) throws Exception {
    String token = listings.sellerWithLocation();
    long sellerId = products.userId(token);

    // The payload alone, and the payload after a link that is valid.
    for (String link : new String[] {payload, ListingTestSupport.photoLink(sellerId) + payload}) {
      ObjectNode body = postBody(TEST_TITLE, TEST_DESCRIPTION, RAW_NEST);
      body.putArray("images").add(link);
      listings.create(token, body.toString())
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath(JSON_CODE).value("LST-006"));
    }

    Long count = jdbcTemplate.queryForObject(
        COUNT_LISTINGS_OF_SELLER_SQL, Long.class, sellerId);
    assertEquals(0L, count.longValue());
    assertTablesIntact();
  }

  /**
   * Builds a JSON body with one text field. The payloads have no double quote, so no escape is
   * needed.
   */
  private static String bodyWith(String name, String value) {
    return "{\"" + name + "\":\"" + value + "\"}";
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DOUBLE_QUOTE,
    PAYLOAD_ADMIN_COMMENT,
  })
  void tagCodeInPathWithSqlInjectionIsNotFound(String payload) throws Exception {
    String admin = support.createAdmin().get(FIELD_ACCESS_TOKEN).asText();
    ObjectNode body = objectMapper.createObjectNode()
        .put("nameVi", "Name")
        .put("nameEn", "Name")
        .put("active", false);
    putPathAs(TAG_PATH, payload, admin, body)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath(JSON_CODE).value(CODE_TAG_001));
    assertTablesIntact();
  }

  @Test
  void tagCodeInPathWithSemicolonIsRejectedByFirewall() throws Exception {
    String admin = support.createAdmin().get(FIELD_ACCESS_TOKEN).asText();
    assertThrows(RequestRejectedException.class,
        () -> putPathAs(TAG_PATH, PAYLOAD_DROP_TABLE, admin, objectMapper.createObjectNode()));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
    PAYLOAD_DOUBLE_QUOTE,
    PAYLOAD_ADMIN_COMMENT,
  })
  void tagCodeInBodyWithSqlInjectionIsRejected(String payload) throws Exception {
    String admin = support.createAdmin().get(FIELD_ACCESS_TOKEN).asText();
    long before = count(COUNT_TAGS_SQL);
    postJsonAs(TAGS_PATH, admin, tagBody(payload, "Name", "Name"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath(JSON_CODE).value(CODE_COM_001));
    assertEquals(before, count(COUNT_TAGS_SQL));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
    PAYLOAD_DOUBLE_QUOTE,
    PAYLOAD_ADMIN_COMMENT,
  })
  void tagNamesStoreSqlInjectionAsPlainData(String payload) throws Exception {
    String admin = support.createAdmin().get(FIELD_ACCESS_TOKEN).asText();
    String code = "INJ_" + support.nextPhone();
    postJsonAs(TAGS_PATH, admin, tagBody(code, payload, payload))
        .andExpect(status().isCreated());
    assertEquals(payload + "|" + payload,
        jdbcTemplate.queryForObject(TAG_NAMES_SQL, String.class, code));

    ObjectNode update = objectMapper.createObjectNode()
        .put("nameVi", "x" + payload)
        .put("nameEn", "y" + payload)
        .put("active", false);
    putPathAs(TAG_PATH, code, admin, update).andExpect(status().isOk());
    assertEquals("x" + payload + "|y" + payload,
        jdbcTemplate.queryForObject(TAG_NAMES_SQL, String.class, code));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
  })
  void listTagCodeWithSqlInjectionIsUnknownTag(String payload) throws Exception {
    mockMvc.perform(get(LIST_PATH).param("tagCode", payload))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath(JSON_CODE).value(CODE_TAG_001));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
  })
  void listingTagWithSqlInjectionIsUnknownTag(String payload) throws Exception {
    String token = listings.sellerWithLocation();
    ObjectNode body = postBody(TEST_TITLE, TEST_DESCRIPTION, RAW_NEST);
    body.putArray("tags").add(payload);

    listings.create(token, body.toString())
        .andExpect(status().isNotFound())
        .andExpect(jsonPath(JSON_CODE).value(CODE_TAG_001));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
  })
  void specialTagCodeWithSqlInjectionIsUnknownTag(String payload) throws Exception {
    String token = listings.sellerWithLocation();
    long postId = listings.idOf(listings.create(token,
        postBody(TEST_TITLE, TEST_DESCRIPTION, RAW_NEST).toString()));

    listings.promote(products.adminToken(), postId,
            ListingTestSupport.promotionBody(0, null, ListingTestSupport.specialTag(payload, null)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath(JSON_CODE).value(CODE_TAG_001));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
  })
  void secondListTagCodeWithSqlInjectionIsUnknownTag(String payload) throws Exception {
    mockMvc.perform(get(LIST_PATH).param("tagCode", "GIFT", payload))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath(JSON_CODE).value(CODE_TAG_001));
    assertTablesIntact();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    PAYLOAD_OR_QUOTED,
    PAYLOAD_OR_COMMENT,
    PAYLOAD_DROP_TABLE,
  })
  void changeListTagCodeWithSqlInjectionIsUnknownTag(String payload) throws Exception {
    mockMvc.perform(get("/api/admin/promotion-changes").param("tagCode", payload)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(products.adminToken())))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath(JSON_CODE).value(CODE_TAG_001));
    assertTablesIntact();
  }

  private ObjectNode tagBody(String code, String nameVi, String nameEn) {
    return objectMapper.createObjectNode()
        .put("code", code)
        .put("nameVi", nameVi)
        .put("nameEn", nameEn)
        .put("special", false);
  }

  private void assertTablesIntact() {
    assertTrue(count(PRODUCT_COUNT_SQL) >= PRODUCT_SEED_MIN);
    assertEquals(SETTING_SEED_COUNT, count(SETTING_COUNT_SQL));
    assertTrue(count(COUNT_USERS_SQL) >= MIN_USER_COUNT);
    assertEquals(PROVINCE_SEED_COUNT, count(PROVINCE_COUNT_SQL));
    assertEquals(COMMUNE_SEED_COUNT, count(COMMUNE_COUNT_SQL));
    // The listing count only shows that the table exists. The query fails if it does not.
    assertTrue(count(LISTING_COUNT_SQL) >= 0L);
  }

  private long count(String sql) {
    return jdbcTemplate.queryForObject(sql, Long.class).longValue();
  }

  private ObjectNode postBody(String title, String description, String productCode) {
    ObjectNode quantity = objectMapper.createObjectNode()
        .put("amount", 0)
        .put("unit", "KG");
    ObjectNode line = objectMapper.createObjectNode()
        .put("productCode", productCode)
        .put("pricePer100g", MINIMUM_PRICE);
    line.set("quantity", quantity);
    ArrayNode lines = objectMapper.createArrayNode();
    lines.add(line);
    ObjectNode body = objectMapper.createObjectNode()
        .put("title", title)
        .put("description", description);
    body.set("lines", lines);
    return body;
  }

  private ResultActions putLocation(String accessToken, String provinceCode, String communeCode)
      throws Exception {
    ObjectNode body = objectMapper.createObjectNode()
        .put("provinceCode", provinceCode)
        .put("communeCode", communeCode);
    return mockMvc.perform(put(LOCATION_PATH)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(accessToken))
        .contentType(MediaType.APPLICATION_JSON)
        .content(body.toString()));
  }

  private ResultActions putPathAs(String template, String pathValue, String accessToken,
      ObjectNode body) throws Exception {
    return mockMvc.perform(put(template, pathValue)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(accessToken))
        .contentType(MediaType.APPLICATION_JSON)
        .content(body.toString()));
  }

  private ResultActions postJson(String path, ObjectNode body) throws Exception {
    return mockMvc.perform(post(path)
        .contentType(MediaType.APPLICATION_JSON)
        .content(body.toString()));
  }

  private ObjectNode loginBody(String phone, String password) {
    return objectMapper.createObjectNode()
        .put("phone", phone)
        .put("password", password);
  }

  private ObjectNode phoneBody(String phone) {
    return objectMapper.createObjectNode().put("phone", phone);
  }

  private ObjectNode resetBody(String phone, String code, String newPassword) {
    return objectMapper.createObjectNode()
        .put("phone", phone)
        .put("code", code)
        .put("newPassword", newPassword);
  }

  private ObjectNode registerBody(String phone, String password) {
    return objectMapper.createObjectNode()
        .put("phone", phone)
        .put("password", password)
        .put("fullName", TEST_FULL_NAME)
        .put("defaultAddress", TEST_ADDRESS);
  }

  private ResultActions postJsonAs(String path, String accessToken, ObjectNode body)
      throws Exception {
    return mockMvc.perform(post(path)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(accessToken))
        .contentType(MediaType.APPLICATION_JSON)
        .content(body.toString()));
  }

  private ResultActions putJsonAs(String path, String accessToken, ObjectNode body)
      throws Exception {
    return mockMvc.perform(put(path)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(accessToken))
        .contentType(MediaType.APPLICATION_JSON)
        .content(body.toString()));
  }
}
