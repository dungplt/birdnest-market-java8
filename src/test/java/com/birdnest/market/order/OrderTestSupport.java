package com.birdnest.market.order;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.listing.ListingTestSupport;
import com.birdnest.market.listing.entity.ListingLineId;
import com.birdnest.market.listing.repository.ListingLineRepository;
import com.birdnest.market.order.entity.CartItem;
import com.birdnest.market.order.entity.CustomerOrder;
import com.birdnest.market.order.entity.OrderStatus;
import com.birdnest.market.order.repository.CartItemRepository;
import com.birdnest.market.order.repository.OrderRepository;
import com.birdnest.market.product.ProductTestSupport;
import com.birdnest.market.product.entity.ProductCode;
import com.birdnest.market.product.entity.SellerStockId;
import com.birdnest.market.product.repository.SellerStockRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Helper of the order API tests. It makes buyers and posts, calls the order endpoints, and sets the
 * state that the seller side will set later (the seller endpoints are not part of this helper).
 */
@Component
public class OrderTestSupport {

  private static final String ORDERS_PATH = "/api/orders";
  private static final String CHECKOUT_BODY = "{}";
  private static final String ORDER_PATH = "/api/orders/{id}";
  private static final String CANCEL_PATH = "/api/orders/{id}/cancel";
  private static final String RECEIPT_PATH = "/api/orders/{id}/confirm-receipt";
  private static final String SELLER_ACTION_PATH = "/api/seller/orders/{id}/{action}";
  private static final String SELLER_SHIP_PATH = "/api/seller/orders/{id}/ship";
  private static final String OUTCOME_OK = "OK";
  private static final int HTTP_OK_MAX = 300;
  private static final String PASSWORD = "Password#123";
  private static final String POST_TITLE = "Nest post";
  private static final String STOCK_GRAMS = "1000";
  private static final String STOCK_GRAMS_TWO_POSTS = "2000";
  private static final String GRAMS_UNIT = "G";
  private static final long RAW_PRICE = 1800000L;
  private static final long CLEANED_PRICE = 2700000L;

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final ProductTestSupport products;
  private final ListingTestSupport listings;
  private final OrderRepository orders;
  private final AppUserRepository users;
  private final ListingLineRepository listingLines;
  private final SellerStockRepository sellerStocks;
  private final CartItemRepository cartItems;
  private final CheckoutTestSupport checkoutApi;

  /**
   * Creates the helper.
   *
   * @param mockMvc the MockMvc of the test context
   * @param support the API test helper
   * @param products the product test helper, to make sellers and users
   * @param listings the post test helper
   * @param orders data access for orders
   * @param users data access for users
   * @param listingLines data access for post lines
   * @param sellerStocks data access for seller stock
   * @param cartItems data access for cart items
   * @param checkoutApi the checkout helper, to check out a cart
   */
  public OrderTestSupport(MockMvc mockMvc, ApiTestSupport support, ProductTestSupport products,
      ListingTestSupport listings, OrderRepository orders, AppUserRepository users,
      ListingLineRepository listingLines, SellerStockRepository sellerStocks,
      CartItemRepository cartItems, CheckoutTestSupport checkoutApi) {
    this.mockMvc = mockMvc;
    this.support = support;
    this.products = products;
    this.listings = listings;
    this.orders = orders;
    this.users = users;
    this.listingLines = listingLines;
    this.sellerStocks = sellerStocks;
    this.cartItems = cartItems;
    this.checkoutApi = checkoutApi;
  }

  /** A logged-in buyer: the token, the user ID, and the phone in the +84 form. */
  public static final class Buyer {

    private final String token;
    private final long id;
    private final String phone;

    Buyer(String token, long id, String phone) {
      this.token = token;
      this.id = id;
      this.phone = phone;
    }

    public String token() {
      return token;
    }

    public long id() {
      return id;
    }

    public String phone() {
      return phone;
    }
  }

  /** A switched-on post of a seller: the seller token, the seller ID, and the post ID. */
  public static final class Post {

    private final String sellerToken;
    private final long sellerId;
    private final long listingId;

    Post(String sellerToken, long sellerId, long listingId) {
      this.sellerToken = sellerToken;
      this.sellerId = sellerId;
      this.listingId = listingId;
    }

    public String sellerToken() {
      return sellerToken;
    }

    public long sellerId() {
      return sellerId;
    }

    public long listingId() {
      return listingId;
    }
  }

  /**
   * Registers a buyer with a new phone and logs in. The profile has a default address.
   *
   * @return the buyer
   * @throws Exception when a request fails
   */
  public Buyer newBuyer() throws Exception {
    String phone = support.nextPhone();
    support.register(phone, PASSWORD);
    String token = support.login(phone, PASSWORD).get("accessToken").asText();
    return new Buyer(token, products.userId(token), support.plus84(phone));
  }

  /**
   * Makes a seller with stock and one switched-on post. The stock is 1000 g of the type on the
   * post. A post has one line, so exactly one of the two grams texts is not null.
   *
   * @param rawGrams the grams of the raw nest line, or null for no line
   * @param cleanedGrams the grams of the cleaned nest line, or null for no line
   * @return the post
   * @throws Exception when a request fails
   */
  public Post newPost(String rawGrams, String cleanedGrams) throws Exception {
    return postOfSeller(listings.sellerWithLocation(), rawGrams, cleanedGrams, STOCK_GRAMS);
  }

  /**
   * Adds a switched-on post to a seller that already has one, with the same rules as
   * {@link #newPost(String, String)}. The stock of each type is set again to 2000 g, so that the
   * two posts of the seller can hold up to 2000 g of a type together.
   *
   * @param seller a post of the seller, from {@link #newPost(String, String)}
   * @param rawGrams the grams of the raw nest line, or null for no line
   * @param cleanedGrams the grams of the cleaned nest line, or null for no line
   * @return the new post, with the same seller token and ID
   * @throws Exception when a request fails
   */
  public Post newPostOfSeller(Post seller, String rawGrams, String cleanedGrams)
      throws Exception {
    return postOfSeller(seller.sellerToken(), rawGrams, cleanedGrams, STOCK_GRAMS_TWO_POSTS);
  }

  /**
   * Makes a seller with two switched-on posts, with the same line on each post.
   *
   * @param rawGrams the grams of the raw nest line on each post, or null for no line
   * @param cleanedGrams the grams of the cleaned nest line on each post, or null for no line
   * @return the two posts, the same seller
   * @throws Exception when a request fails
   */
  public List<Post> newSellerWithTwoPosts(String rawGrams, String cleanedGrams) throws Exception {
    Post first = newPost(rawGrams, cleanedGrams);
    return Arrays.asList(first, newPostOfSeller(first, rawGrams, cleanedGrams));
  }

  /**
   * Returns a seller as a buyer: the same user, with the token of the seller and its phone.
   *
   * @param seller a post of the seller
   * @return the buyer, with the seller ID
   */
  public Buyer sellerAsBuyer(Post seller) {
    String phone = users.findById(seller.sellerId()).orElseThrow(IllegalStateException::new)
        .getPhone();
    return new Buyer(seller.sellerToken(), seller.sellerId(), phone);
  }

  /**
   * Puts an item in the cart of a buyer, straight in the database. The grams are not checked
   * against the post, so a test can also put an item above the line quantity.
   *
   * @param buyer the buyer
   * @param listingId the post ID
   * @param code the product type
   * @param grams the grams, 50 or more, in steps of 50
   * @param sugar true when the buyer asks for sugar
   * @param driedApple true when the buyer asks for dried apple
   */
  public void putCartItem(Buyer buyer, long listingId, ProductCode code, long grams,
      boolean sugar, boolean driedApple) {
    cartItems.save(new CartItem(buyer.id(), listingId, code, grams, sugar, driedApple,
        Instant.now()));
  }

  /**
   * Puts an item with both add-ons on in the cart of a buyer.
   *
   * @param buyer the buyer
   * @param post the post
   * @param code the product type
   * @param grams the grams, 50 or more, in steps of 50
   */
  public void putCartItem(Buyer buyer, Post post, ProductCode code, long grams) {
    putCartItem(buyer, post.listingId(), code, grams, true, true);
  }

  /**
   * Reads the cart items of a buyer, from the database.
   *
   * @param buyerId the buyer ID
   * @return the items, empty when the cart is empty
   */
  public List<CartItem> cartItems(long buyerId) {
    return cartItems.findByBuyerId(buyerId);
  }

  /**
   * Empties the cart of a buyer, straight in the database.
   *
   * @param buyerId the buyer ID
   */
  public void clearCart(long buyerId) {
    cartItems.deleteAll(cartItems.findByBuyerId(buyerId));
  }

  private Post postOfSeller(String token, String rawGrams, String cleanedGrams,
      String stockGrams) throws Exception {
    List<String> lines = new ArrayList<>();
    if (rawGrams != null) {
      listings.setStock(token, ProductCode.RAW_NEST.name(), stockGrams, GRAMS_UNIT)
          .andExpect(status().isOk());
      lines.add(ListingTestSupport.line(ProductCode.RAW_NEST.name(), RAW_PRICE, rawGrams,
          GRAMS_UNIT));
    }
    if (cleanedGrams != null) {
      listings.setStock(token, ProductCode.CLEANED_NEST.name(), stockGrams, GRAMS_UNIT)
          .andExpect(status().isOk());
      lines.add(ListingTestSupport.line(ProductCode.CLEANED_NEST.name(), CLEANED_PRICE,
          cleanedGrams, GRAMS_UNIT));
    }
    ResultActions created = listings.create(token,
        ListingTestSupport.postBody(POST_TITLE, lines.toArray(new String[0])))
        .andExpect(status().isCreated());
    return new Post(token, products.userId(token), listings.idOf(created));
  }

  /**
   * Lists the orders of the buyer of a token.
   *
   * @param token the access token, or null to send no token
   * @param query the query text, for example {@code ?status=PLACED&size=2}, or empty
   * @return the result of the request
   * @throws Exception when the request fails
   */
  public ResultActions listOrders(String token, String query) throws Exception {
    return mockMvc.perform(withToken(get(ORDERS_PATH + query), token));
  }

  /**
   * Reads one order.
   *
   * @param token the access token, or null to send no token
   * @param id the order ID
   * @return the result of the request
   * @throws Exception when the request fails
   */
  public ResultActions getOrder(String token, long id) throws Exception {
    return mockMvc.perform(withToken(get(ORDER_PATH, id), token));
  }

  /**
   * Cancels an order.
   *
   * @param token the access token, or null to send no token
   * @param id the order ID
   * @return the result of the request
   * @throws Exception when the request fails
   */
  public ResultActions cancelOrder(String token, long id) throws Exception {
    return mockMvc.perform(withToken(post(CANCEL_PATH, id), token));
  }

  /**
   * Confirms the receipt of an order.
   *
   * @param token the access token, or null to send no token
   * @param id the order ID
   * @return the result of the request
   * @throws Exception when the request fails
   */
  public ResultActions confirmReceipt(String token, long id) throws Exception {
    return mockMvc.perform(withToken(post(RECEIPT_PATH, id), token));
  }

  /**
   * Calls a seller action on an order: confirm, reject, or deliver.
   *
   * @param token the access token of the seller
   * @param id the order ID
   * @param action the action name in the path, for example {@code confirm}
   * @return the result of the request
   * @throws Exception when the request fails
   */
  public ResultActions sellerAction(String token, long id, String action) throws Exception {
    return mockMvc.perform(withToken(post(SELLER_ACTION_PATH, id, action), token));
  }

  /**
   * Ships an order with a trip link body.
   *
   * @param token the access token of the seller
   * @param id the order ID
   * @param body the JSON body, for example {@code {"tripLink":"https://..."}}
   * @return the result of the request
   * @throws Exception when the request fails
   */
  public ResultActions shipOrder(String token, long id, String body) throws Exception {
    return mockMvc.perform(withToken(post(SELLER_SHIP_PATH, id), token)
        .contentType(MediaType.APPLICATION_JSON)
        .content(body));
  }

  /**
   * Switches a post on or off.
   *
   * @param token the access token of the seller
   * @param listingId the post ID
   * @param active the new state
   * @return the result of the request
   * @throws Exception when the request fails
   */
  public ResultActions setActive(String token, long listingId, boolean active) throws Exception {
    return listings.setActive(token, listingId, active);
  }

  /**
   * Reads the ID of the order in a response.
   *
   * @param result the result of a request that returns an order, already checked
   * @return the order ID
   * @throws Exception when the body is not JSON
   */
  public long idOf(ResultActions result) throws Exception {
    return support.readJson(result.andReturn()).get("id").asLong();
  }

  /**
   * Places an order of one raw nest line on a post. It puts the line in the cart of the buyer,
   * checks out the cart, checks for 201, and returns the ID of the order.
   *
   * @param buyer the buyer
   * @param post the post
   * @param grams the ordered grams, as text, for example {@code "300"}
   * @return the order ID
   * @throws Exception when the request fails
   */
  public long placeLine(Buyer buyer, Post post, String grams) throws Exception {
    putCartItem(buyer, post, ProductCode.RAW_NEST, Long.parseLong(grams));
    ResultActions placed = checkoutApi.checkout(buyer.token(), CHECKOUT_BODY)
        .andExpect(status().isCreated());
    return support.readJson(placed.andReturn()).get("orders").get(0).get("id").asLong();
  }

  /**
   * Turns a response into a short outcome for the concurrency tests: {@code OK} for a 2xx status,
   * otherwise the error code of the body.
   *
   * @param result the result of a request
   * @return {@code OK} or the error code, for example {@code ORD-002}
   * @throws Exception when the body is not JSON
   */
  public String outcomeOf(MvcResult result) throws Exception {
    if (result.getResponse().getStatus() < HTTP_OK_MAX) {
      return OUTCOME_OK;
    }
    return support.readJson(result).get("code").asText();
  }

  /**
   * Sets the status of an order, as the seller side does later. Only for the tests.
   *
   * @param orderId the order ID
   * @param status the new status
   */
  public void setStatus(long orderId, OrderStatus status) {
    CustomerOrder order = orders.findById(orderId).orElseThrow(IllegalStateException::new);
    order.setStatus(status);
    orders.save(order);
  }

  /**
   * Locks a seller in the database, as the admin does. The seller is not public after this.
   *
   * @param sellerId the seller ID
   */
  public void lockSeller(long sellerId) {
    AppUser seller = users.findById(sellerId).orElseThrow(IllegalStateException::new);
    seller.setLocked(true);
    users.save(seller);
  }

  /**
   * Blanks the default address of a buyer in the database. The column is NOT NULL, so an empty
   * text is the only way to have no address.
   *
   * @param buyerId the buyer ID
   */
  public void blankDefaultAddress(long buyerId) {
    AppUser buyer = users.findById(buyerId).orElseThrow(IllegalStateException::new);
    buyer.setDefaultAddress("");
    users.save(buyer);
  }

  /**
   * Reads the grams on a post line.
   *
   * @param listingId the post ID
   * @param code the product type
   * @return the grams on the line
   */
  public long postGrams(long listingId, ProductCode code) {
    return listingLines.findById(new ListingLineId(listingId, code))
        .orElseThrow(IllegalStateException::new).getGrams();
  }

  /**
   * Reads the seller stock of a type.
   *
   * @param sellerId the seller ID
   * @param code the product type
   * @return the grams of the stock
   */
  public long stockGrams(long sellerId, ProductCode code) {
    return sellerStocks.findById(new SellerStockId(sellerId, code))
        .orElseThrow(IllegalStateException::new).getGrams();
  }

  private MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder request,
      String token) {
    if (token == null) {
      return request;
    }
    return request.header(HttpHeaders.AUTHORIZATION, support.bearer(token));
  }
}
