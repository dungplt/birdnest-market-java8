package com.birdnest.market.order;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.listing.entity.ListingLineId;
import com.birdnest.market.listing.repository.ListingLineRepository;
import com.birdnest.market.product.entity.ProductCode;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Helper of the cart tests. It calls the cart endpoints, and it changes a post line in the
 * database, so that a test can make the line price or the line grams change after an item is in the
 * cart.
 */
@Component
public class CartTestSupport {

  private static final String CART_PATH = "/api/cart";
  private static final String ITEMS_PATH = "/api/cart/items";
  private static final String ITEM_PATH = "/api/cart/items/{listingId}/{productCode}";
  private static final String UNIT_G = "G";

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final ListingLineRepository listingLines;

  /**
   * Creates the helper.
   *
   * @param mockMvc the MockMvc of the test context
   * @param support the API test helper
   * @param listingLines data access for post lines
   */
  public CartTestSupport(MockMvc mockMvc, ApiTestSupport support,
      ListingLineRepository listingLines) {
    this.mockMvc = mockMvc;
    this.support = support;
    this.listingLines = listingLines;
  }

  /**
   * Builds the body of a cart item, in grams.
   *
   * @param listingId the post ID
   * @param productCode the product type text
   * @param grams the grams, in steps of 50
   * @param extra fields to add after the quantity, each starting with a comma, or empty; for
   *     example {@code ,"sugar":false}
   * @return the JSON body
   */
  public static String itemBody(long listingId, String productCode, long grams, String extra) {
    return "{\"listingId\":" + listingId + ",\"productCode\":\"" + productCode
        + "\",\"quantity\":{\"amount\":" + grams + ",\"unit\":\"" + UNIT_G + "\"}" + extra + "}";
  }

  /**
   * Puts an item in the cart through the API.
   *
   * @param token the access token, or null to send no token
   * @param body the JSON body, see {@link #itemBody(long, String, long, String)}
   * @return the result of the request
   * @throws Exception when the request fails
   */
  public ResultActions putItem(String token, String body) throws Exception {
    return mockMvc.perform(withToken(put(ITEMS_PATH), token)
        .contentType(MediaType.APPLICATION_JSON)
        .content(body));
  }

  /**
   * Reads the cart through the API.
   *
   * @param token the access token, or null to send no token
   * @return the result of the request
   * @throws Exception when the request fails
   */
  public ResultActions getCart(String token) throws Exception {
    return mockMvc.perform(withToken(get(CART_PATH), token));
  }

  /**
   * Removes one item from the cart through the API.
   *
   * @param token the access token, or null to send no token
   * @param listingId the post ID
   * @param productCode the product type text
   * @return the result of the request
   * @throws Exception when the request fails
   */
  public ResultActions removeItem(String token, long listingId, String productCode)
      throws Exception {
    return mockMvc.perform(withToken(delete(ITEM_PATH, listingId, productCode), token));
  }

  /**
   * Empties the cart through the API.
   *
   * @param token the access token, or null to send no token
   * @return the result of the request
   * @throws Exception when the request fails
   */
  public ResultActions clearCart(String token) throws Exception {
    return mockMvc.perform(withToken(delete(CART_PATH), token));
  }

  /**
   * Sets the grams on a post line, in the database.
   *
   * @param listingId the post ID
   * @param code the product type
   * @param grams the new grams on the line
   */
  public void setLineGrams(long listingId, ProductCode code, long grams) {
    ListingLineId key = new ListingLineId(listingId, code);
    listingLines.findById(key).ifPresent(line -> {
      line.setGrams(grams);
      listingLines.save(line);
    });
  }

  /**
   * Sets the price of a post line, in the database.
   *
   * @param listingId the post ID
   * @param code the product type
   * @param price the new price per 100 g
   */
  public void setLinePrice(long listingId, ProductCode code, long price) {
    ListingLineId key = new ListingLineId(listingId, code);
    listingLines.findById(key).ifPresent(line -> {
      line.setPricePer100g(price);
      listingLines.save(line);
    });
  }

  private MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder request,
      String token) {
    if (token == null) {
      return request;
    }
    return request.header(HttpHeaders.AUTHORIZATION, support.bearer(token));
  }
}
