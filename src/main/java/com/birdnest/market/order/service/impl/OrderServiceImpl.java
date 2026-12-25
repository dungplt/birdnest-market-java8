package com.birdnest.market.order.service.impl;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.common.Money;
import com.birdnest.market.common.PageResponse;
import com.birdnest.market.common.PhoneNumbers;
import com.birdnest.market.common.Quantities;
import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.listing.entity.Listing;
import com.birdnest.market.listing.entity.ListingLine;
import com.birdnest.market.listing.repository.ListingRepository;
import com.birdnest.market.order.dto.CheckoutRequest;
import com.birdnest.market.order.dto.CheckoutResponse;
import com.birdnest.market.order.dto.OrderResponse;
import com.birdnest.market.order.entity.CartItem;
import com.birdnest.market.order.entity.CustomerOrder;
import com.birdnest.market.order.entity.OrderLine;
import com.birdnest.market.order.entity.OrderStatus;
import com.birdnest.market.order.repository.CartItemRepository;
import com.birdnest.market.order.repository.OrderRepository;
import com.birdnest.market.order.service.OrderLocks;
import com.birdnest.market.order.service.OrderService;
import com.birdnest.market.order.service.OrderStock;
import com.birdnest.market.order.service.OrderViews;
import com.birdnest.market.product.entity.ProductCode;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Buyer side of the direct orders. A checkout locks the user rows before it reads the cart and the
 * posts. The actions on an existing order use {@link OrderLocks}, which locks the seller row and
 * then the order row.
 */
@Service
public class OrderServiceImpl implements OrderService {

  private static final String PAYMENT_COD = "COD";
  private static final String PAYMENT_ONLINE = "ONLINE";

  private final OrderRepository orders;
  private final ListingRepository listings;
  private final AppUserRepository users;
  private final CartItemRepository cartItems;
  private final OrderLocks orderLocks;
  private final OrderStock orderStock;
  private final OrderViews views;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param orders data access for orders
   * @param listings data access for posts
   * @param users data access for users, to lock the seller row
   * @param cartItems data access for the cart of a buyer
   * @param orderLocks takes the seller and order locks of an existing order
   * @param orderStock moves the grams of an order
   * @param views builds the API format of orders
   * @param clock the clock for all times
   */
  public OrderServiceImpl(OrderRepository orders, ListingRepository listings,
      AppUserRepository users, CartItemRepository cartItems, OrderLocks orderLocks,
      OrderStock orderStock, OrderViews views, Clock clock) {
    this.orders = orders;
    this.listings = listings;
    this.users = users;
    this.cartItems = cartItems;
    this.orderLocks = orderLocks;
    this.orderStock = orderStock;
    this.views = views;
    this.clock = clock;
  }

  /**
   * Checks out the cart in one transaction. The locks come before any post is read, and every
   * item is checked before any line changes.
   */
  @Transactional
  @Override
  public CheckoutResponse checkout(Long buyerId, CheckoutRequest request) {
    String paymentMethod = request.getPaymentMethod() == null
        ? PAYMENT_COD
        : request.getPaymentMethod();
    if (PAYMENT_ONLINE.equals(paymentMethod)) {
      throw new BusinessException(ErrorCode.ONLINE_NOT_AVAILABLE);
    }
    // Scalar read: no entity is loaded before the locks.
    List<Long> sellerIds = cartItems.findSellerIdsOfCart(buyerId);
    if (sellerIds.isEmpty()) {
      throw new BusinessException(ErrorCode.CART_EMPTY);
    }
    // One pass in ascending ID order. Two checkouts cannot wait for each other this way.
    SortedSet<Long> lockSet = new TreeSet<>(sellerIds);
    lockSet.add(buyerId);
    for (Long userId : lockSet) {
      users.lockById(userId);
    }
    // The buyer row is read after its lock, so the profile is current.
    AppUser buyer = users.findById(buyerId)
        .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
    String address = request.getDeliveryAddress() == null
        ? buyer.getDefaultAddress()
        : request.getDeliveryAddress();
    if (address == null || address.trim().isEmpty()) {
      throw new BusinessException(ErrorCode.VALIDATION_FAILED);
    }
    String phone = request.getPhone() == null
        ? buyer.getPhone()
        : PhoneNumbers.normalize(request.getPhone());
    // Fresh read after the locks. An item added by another request since the first read is refused.
    List<CartItem> items = cartItems.findByBuyerId(buyerId);
    if (items.isEmpty()) {
      throw new BusinessException(ErrorCode.CART_EMPTY);
    }
    for (CartItem item : items) {
      Long sellerId = listings.findSellerIdById(item.getListingId()).orElse(null);
      if (!sellerIds.contains(sellerId)) {
        throw new BusinessException(ErrorCode.CART_CHANGED);
      }
    }
    // Every item is checked before any line changes.
    Map<CartItem, Listing> posts = new LinkedHashMap<>();
    for (CartItem item : items) {
      Listing post = listings.findPublicById(item.getListingId())
          .orElseThrow(() -> new BusinessException(ErrorCode.LISTING_NOT_FOUND));
      if (buyerId.equals(post.getSellerId())) {
        throw new BusinessException(ErrorCode.OWN_LISTING);
      }
      ListingLine postLine = linesByCode(post).get(item.getProductCode());
      if (postLine == null || item.getGrams() > postLine.getGrams()) {
        long left = postLine == null ? 0 : postLine.getGrams();
        throw new BusinessException(ErrorCode.LINE_QUANTITY_NOT_ENOUGH,
            "Only " + Quantities.toResponse(left).getText() + " left.");
      }
      if (item.getGrams() < ValidationLimits.STOCK_STEP_GRAMS) {
        throw new BusinessException(ErrorCode.QUANTITY_INVALID);
      }
      posts.put(item, post);
    }
    // All checks passed. Make one order for each seller, and move the grams from the lines.
    Instant now = Instant.now(clock);
    Map<Long, CustomerOrder> ordersBySeller = new TreeMap<>();
    for (Map.Entry<CartItem, Listing> entry : posts.entrySet()) {
      CartItem item = entry.getKey();
      Listing post = entry.getValue();
      ListingLine postLine = linesByCode(post).get(item.getProductCode());
      CustomerOrder order = ordersBySeller.get(post.getSellerId());
      if (order == null) {
        order = new CustomerOrder();
        order.setBuyerId(buyerId);
        order.setSellerId(post.getSellerId());
        order.setStatus(OrderStatus.PLACED);
        order.setPaymentMethod(paymentMethod);
        order.setDeliveryAddress(address);
        order.setPhone(phone);
        order.setCreatedAt(now);
        order.setUpdatedAt(now);
        ordersBySeller.put(post.getSellerId(), order);
      }
      long price = postLine.getPricePer100g();
      long grams = item.getGrams();
      long lineTotal = Money.lineTotal(price, grams);
      OrderLine line = new OrderLine(item.getListingId(), post.getTitle(), item.getProductCode(),
          price, grams, item.isSugar(), item.isDriedApple(), lineTotal);
      line.setCustomerOrder(order);
      order.getLines().add(line);
      order.setTotalAmount(order.getTotalAmount() + lineTotal);
      postLine.setGrams(postLine.getGrams() - grams);
    }
    for (CustomerOrder order : ordersBySeller.values()) {
      orders.save(order);
    }
    cartItems.deleteAll(items);
    return new CheckoutResponse(views.views(ordersBySeller.values()));
  }

  @Transactional(readOnly = true)
  @Override
  public PageResponse<OrderResponse> listOwn(Long buyerId, OrderStatus status, Integer page,
      Integer size) {
    Page<CustomerOrder> found = orders.findBuyerPage(buyerId, status, pageOf(page, size));
    return new PageResponse<>(views.views(found.getContent()), found.getNumber(),
        found.getSize(), found.getTotalElements(), found.getTotalPages());
  }

  @Transactional(readOnly = true)
  @Override
  public OrderResponse get(Long userId, Long orderId) {
    CustomerOrder order = orders.findById(orderId)
        .filter(found -> userId.equals(found.getBuyerId()) || userId.equals(found.getSellerId()))
        .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
    return views.view(order);
  }

  @Transactional
  @Override
  public OrderResponse cancel(Long buyerId, Long orderId) {
    CustomerOrder order = lockOwnOrder(buyerId, orderId);
    changeStatus(order, OrderStatus.CANCELLED);
    orderStock.giveBack(order);
    return views.view(order);
  }

  @Transactional
  @Override
  public OrderResponse confirmReceipt(Long buyerId, Long orderId) {
    CustomerOrder order = lockOwnOrder(buyerId, orderId);
    // Both status changes come first, so the order row is written once. Two writes of the row
    // in one transaction make Postgres lock the buyer row for the foreign key check.
    changeStatus(order, OrderStatus.CUSTOMER_CONFIRMED);
    changeStatus(order, OrderStatus.COMPLETED);
    orderStock.complete(order);
    return views.view(order);
  }

  /** Locks the order, then checks that the caller is its buyer. Another user gets not found. */
  private CustomerOrder lockOwnOrder(Long buyerId, Long orderId) {
    CustomerOrder order = orderLocks.lockOrder(orderId);
    if (!buyerId.equals(order.getBuyerId())) {
      throw new BusinessException(ErrorCode.ORDER_NOT_FOUND);
    }
    return order;
  }

  private void changeStatus(CustomerOrder order, OrderStatus to) {
    if (!order.getStatus().canGo(to)) {
      throw new BusinessException(ErrorCode.ORDER_STATUS_INVALID);
    }
    order.setStatus(to);
    order.setUpdatedAt(Instant.now(clock));
  }

  private static Map<ProductCode, ListingLine> linesByCode(Listing post) {
    return post.getLines().stream()
        .collect(Collectors.toMap(ListingLine::getProductCode, line -> line));
  }

  private static PageRequest pageOf(Integer page, Integer size) {
    int pageIndex = page == null ? ValidationLimits.PAGE_DEFAULT : page;
    int pageSize = size == null ? ValidationLimits.PAGE_SIZE_DEFAULT : size;
    if (pageIndex < ValidationLimits.PAGE_DEFAULT || pageSize < 1
        || pageSize > ValidationLimits.PAGE_SIZE_MAX) {
      throw new BusinessException(ErrorCode.VALIDATION_FAILED);
    }
    // The repository query already orders the page: newest first.
    return PageRequest.of(pageIndex, pageSize);
  }
}
