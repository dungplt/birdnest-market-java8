package com.birdnest.market.listing;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.QuantityUnit;
import com.birdnest.market.listing.dto.LineRequest;
import com.birdnest.market.listing.dto.PostRequest;
import com.birdnest.market.listing.dto.QuantityRequest;
import com.birdnest.market.location.dto.LocationRequest;
import com.birdnest.market.location.service.LocationService;
import com.birdnest.market.product.ProductTestSupport;
import com.birdnest.market.product.dto.StockRequest;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Helpers for listing tests: sellers with a location, and request bodies for posts. */
@Component
public class ListingTestSupport {

  private static final String LOCATION_PATH = "/api/seller/location";
  private static final String LISTINGS_PATH = "/api/seller/listings";
  private static final String LISTING_PATH = "/api/seller/listings/{id}";
  private static final String ACTIVE_PATH = "/api/seller/listings/{id}/active";
  private static final String TAGS_PATH = "/api/admin/tags";
  private static final String TAG_PATH = "/api/admin/tags/{code}";
  private static final String PROMOTION_PATH = "/api/admin/listings/{id}/promotion";
  private static final String PRICE_PATH = "/api/seller/prices/{productCode}";
  private static final String STOCK_PATH = "/api/seller/stock/{productCode}";
  private static final String PROVINCE_HANOI = "01";
  private static final String COMMUNE_BA_DINH = "00004";

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final ProductTestSupport products;
  private final LocationService locations;

  /**
   * Creates the helper.
   *
   * @param mockMvc the MockMvc of the test context
   * @param support the API test helper
   * @param products the product test helper
   * @param locations the location logic, to set a seller location without a token
   */
  public ListingTestSupport(MockMvc mockMvc, ApiTestSupport support,
      ProductTestSupport products, LocationService locations) {
    this.mockMvc = mockMvc;
    this.support = support;
    this.products = products;
    this.locations = locations;
  }

  /**
   * Makes a seller through the API, and sets its location to Hanoi, Ba Dinh.
   *
   * @return the access token of the seller
   * @throws Exception when a request fails
   */
  public String sellerWithLocation() throws Exception {
    String token = products.newSellerToken();
    setLocation(token).andExpect(status().isOk());
    return token;
  }

  /**
   * Makes a seller in the database with a location, and no token.
   *
   * @return the user ID of the seller
   */
  public long directSeller() {
    long sellerId = products.saveUser(true);
    LocationRequest request = new LocationRequest();
    request.setProvinceCode(PROVINCE_HANOI);
    request.setCommuneCode(COMMUNE_BA_DINH);
    locations.setOwnLocation(sellerId, request);
    return sellerId;
  }

  /**
   * Sets the location of the seller of a token to Hanoi, Ba Dinh.
   *
   * @param token the access token
   * @return the result of the request
   * @throws Exception when the request fails
   */
  public ResultActions setLocation(String token) throws Exception {
    String body = "{\"provinceCode\":\"" + PROVINCE_HANOI + "\",\"communeCode\":\""
        + COMMUNE_BA_DINH + "\"}";
    return mockMvc.perform(put(LOCATION_PATH)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(token))
        .contentType(MediaType.APPLICATION_JSON)
        .content(body));
  }

  /**
   * Sets the stock of a seller for one product.
   *
   * @param token the access token
   * @param productCode the product code
   * @param amount the amount, as JSON number text
   * @param unit the unit, KG or G
   * @return the result of the request
   * @throws Exception when the request fails
   */
  public ResultActions setStock(String token, String productCode, String amount, String unit)
      throws Exception {
    return mockMvc.perform(put(STOCK_PATH, productCode)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(token))
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"amount\":" + amount + ",\"unit\":\"" + unit + "\"}"));
  }

  /**
   * Sets the seller price for one product.
   *
   * @param token the access token
   * @param productCode the product code
   * @param price the price per 100 g
   * @return the result of the request
   * @throws Exception when the request fails
   */
  public ResultActions setPrice(String token, String productCode, long price) throws Exception {
    return mockMvc.perform(put(PRICE_PATH, productCode)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(token))
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"pricePer100g\":" + price + "}"));
  }

  /**
   * Creates a post.
   *
   * @param token the access token
   * @param body the request body, see {@link #postBody(String, String...)}
   * @return the result of the request
   * @throws Exception when the request fails
   */
  public ResultActions create(String token, String body) throws Exception {
    return mockMvc.perform(post(LISTINGS_PATH)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(token))
        .contentType(MediaType.APPLICATION_JSON)
        .content(body));
  }

  /**
   * Replaces a post.
   *
   * @param token the access token
   * @param id the post ID
   * @param body the request body
   * @return the result of the request
   * @throws Exception when the request fails
   */
  public ResultActions update(String token, long id, String body) throws Exception {
    return mockMvc.perform(put(LISTING_PATH, id)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(token))
        .contentType(MediaType.APPLICATION_JSON)
        .content(body));
  }

  /**
   * Switches a post on or off.
   *
   * @param token the access token
   * @param id the post ID
   * @param active the new state
   * @return the result of the request
   * @throws Exception when the request fails
   */
  public ResultActions setActive(String token, long id, boolean active) throws Exception {
    return mockMvc.perform(put(ACTIVE_PATH, id)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(token))
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"active\":" + active + "}"));
  }

  /**
   * Lists the posts of the seller of a token.
   *
   * @param token the access token
   * @return the result of the request
   * @throws Exception when the request fails
   */
  public ResultActions listOwn(String token) throws Exception {
    return mockMvc.perform(get(LISTINGS_PATH)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(token)));
  }

  /**
   * Reads the ID of the post in a response.
   *
   * @param result the result of a create request, already checked
   * @return the post ID
   * @throws Exception when the body is not JSON
   */
  public long idOf(ResultActions result) throws Exception {
    return support.readJson(result.andReturn()).get("id").asLong();
  }

  /**
   * Builds a post body with a fixed description.
   *
   * @param title the title text
   * @param lines the line bodies, see {@link #line(String, Long, String, String)}
   * @return the JSON body
   */
  public static String postBody(String title, String... lines) {
    return "{\"title\":\"" + title + "\",\"description\":\"Fresh\",\"lines\":["
        + String.join(",", Arrays.asList(lines)) + "]}";
  }

  /**
   * Builds one line body.
   *
   * @param productCode the product code text
   * @param price the price per 100 g, or null to leave it out
   * @param amount the amount, as JSON number text
   * @param unit the unit, KG or G
   * @return the JSON body of the line
   */
  public static String line(String productCode, Long price, String amount, String unit) {
    String priceText = price == null ? "" : "\"pricePer100g\":" + price + ",";
    return "{\"productCode\":\"" + productCode + "\"," + priceText
        + "\"quantity\":{\"amount\":" + amount + ",\"unit\":\"" + unit + "\"}}";
  }

  /**
   * Builds a post request for the service tests.
   *
   * @param title the title text
   * @param lines the lines, see {@link #lineOf(String, String, String, QuantityUnit)}
   * @return the request
   */
  public static PostRequest postRequest(String title, LineRequest... lines) {
    PostRequest request = new PostRequest();
    request.setTitle(title);
    request.setDescription("Fresh");
    request.setLines(Arrays.asList(lines));
    return request;
  }

  /**
   * Builds a line request for the service tests.
   *
   * @param productCode the product code text
   * @param price the price per 100 g as text, or null to leave it out
   * @param amount the amount as text
   * @param unit the unit
   * @return the request
   */
  public static LineRequest lineOf(String productCode, String price, String amount,
      QuantityUnit unit) {
    QuantityRequest quantity = new QuantityRequest();
    quantity.setAmount(new BigDecimal(amount));
    quantity.setUnit(unit);
    LineRequest line = new LineRequest();
    line.setProductCode(productCode);
    line.setPricePer100g(price == null ? null : new BigDecimal(price));
    line.setQuantity(quantity);
    return line;
  }

  /**
   * Builds a stock request for the service tests.
   *
   * @param amount the amount as text
   * @param unit the unit
   * @return the request
   */
  public static StockRequest stockRequest(String amount, QuantityUnit unit) {
    StockRequest request = new StockRequest();
    request.setAmount(new BigDecimal(amount));
    request.setUnit(unit);
    return request;
  }

  /**
   * Builds a new photo link of a seller, in the made-up cloud of the tests.
   *
   * @param sellerId the seller ID
   * @return the link
   */
  public static String photoLink(long sellerId) {
    return "https://res.cloudinary.com/demo-cloud/image/upload/v1/listing-photos/" + sellerId
        + "/" + UUID.randomUUID() + ".jpg";
  }

  /**
   * Adds the images field to a post body.
   *
   * @param body the post body, see {@link #postBody(String, String...)}
   * @param links the photo links in order
   * @return the JSON body
   */
  public static String withImages(String body, String... links) {
    String list = links.length == 0 ? "" : "\"" + String.join("\",\"", links) + "\"";
    return body.substring(0, body.length() - 1) + ",\"images\":[" + list + "]}";
  }

  /**
   * Adds a new tag through the admin API.
   *
   * @param admin the access token of an admin
   * @param special true for a special tag
   * @return the code of the tag
   * @throws Exception when the request fails
   */
  public String newTag(String admin, boolean special) throws Exception {
    String code = "T" + UUID.randomUUID().toString().replace("-", "").toUpperCase(Locale.ROOT);
    mockMvc.perform(post(TAGS_PATH)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(admin))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"code\":\"" + code + "\",\"nameVi\":\"Ten\",\"nameEn\":\"Name\","
                + "\"special\":" + special + "}"))
        .andExpect(status().isCreated());
    return code;
  }

  /**
   * Switches a tag on or off through the admin API.
   *
   * @param admin the access token of an admin
   * @param code the tag code
   * @param active the new state
   * @throws Exception when the request fails
   */
  public void switchTag(String admin, String code, boolean active) throws Exception {
    mockMvc.perform(put(TAG_PATH, code)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(admin))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"nameVi\":\"Ten\",\"nameEn\":\"Name\",\"active\":" + active + "}"))
        .andExpect(status().isOk());
  }

  /**
   * Switches a tag on and sets its period through the admin API.
   *
   * @param admin the access token of an admin
   * @param code the tag code
   * @param startsAt the start of the period, or null
   * @param endsAt the end of the period, or null
   * @throws Exception when the request fails
   */
  public void setTagPeriod(String admin, String code, Instant startsAt, Instant endsAt)
      throws Exception {
    mockMvc.perform(put(TAG_PATH, code)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(admin))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"nameVi\":\"Ten\",\"nameEn\":\"Name\",\"active\":true,\"startsAt\":"
                + jsonTime(startsAt) + ",\"endsAt\":" + jsonTime(endsAt) + "}"))
        .andExpect(status().isOk());
  }

  /**
   * Sets the promotion of a post through the admin API.
   *
   * @param admin the access token of an admin
   * @param id the post ID
   * @param body the request body, see {@link #promotionBody(int, Instant, String...)}
   * @return the result of the request
   * @throws Exception when the request fails
   */
  public ResultActions promote(String admin, long id, String body) throws Exception {
    return mockMvc.perform(put(PROMOTION_PATH, id)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(admin))
        .contentType(MediaType.APPLICATION_JSON)
        .content(body));
  }

  /**
   * Reads the promotion of a post through the admin API.
   *
   * @param admin the access token of an admin
   * @param id the post ID
   * @return the result of the request
   * @throws Exception when the request fails
   */
  public ResultActions promotion(String admin, long id) throws Exception {
    return mockMvc.perform(get(PROMOTION_PATH, id)
        .header(HttpHeaders.AUTHORIZATION, support.bearer(admin)));
  }

  /**
   * Builds a promotion body.
   *
   * @param priority the priority
   * @param endsAt the end of the priority, or null
   * @param specialTags the tag bodies, see {@link #specialTag(String, Instant)}
   * @return the JSON body
   */
  public static String promotionBody(int priority, Instant endsAt, String... specialTags) {
    return "{\"priority\":" + priority + ",\"priorityEndsAt\":" + jsonTime(endsAt)
        + ",\"specialTags\":[" + String.join(",", specialTags) + "]}";
  }

  /**
   * Builds one special tag item of a promotion body.
   *
   * @param code the tag code
   * @param endsAt the end of the tag, or null
   * @return the JSON body
   */
  public static String specialTag(String code, Instant endsAt) {
    return "{\"code\":\"" + code + "\",\"endsAt\":" + jsonTime(endsAt) + "}";
  }

  /**
   * Adds the tags field to a post body.
   *
   * @param body the post body, see {@link #postBody(String, String...)}
   * @param codes the tag codes
   * @return the JSON body
   */
  public static String withTags(String body, String... codes) {
    String list = codes.length == 0 ? "" : "\"" + String.join("\",\"", codes) + "\"";
    return body.substring(0, body.length() - 1) + ",\"tags\":[" + list + "]}";
  }

  private static String jsonTime(Instant time) {
    return time == null ? "null" : "\"" + time + "\"";
  }
}
