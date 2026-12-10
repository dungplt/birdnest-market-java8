package com.birdnest.market.product.service.impl;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.product.dto.PriceRequest;
import com.birdnest.market.product.dto.PriceResponse;
import com.birdnest.market.product.entity.Product;
import com.birdnest.market.product.entity.ProductCode;
import com.birdnest.market.product.entity.SellerPrice;
import com.birdnest.market.product.entity.SellerPriceId;
import com.birdnest.market.product.repository.ProductRepository;
import com.birdnest.market.product.repository.SellerPriceRepository;
import com.birdnest.market.product.service.SellerPriceService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Price per 100 g of each seller for each product. */
@Service
public class SellerPriceServiceImpl implements SellerPriceService {

  private final SellerPriceRepository prices;
  private final ProductRepository products;
  private final AppUserRepository users;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param prices data access for seller prices
   * @param products data access for products, to read the minimum price
   * @param users data access for users, to read the seller flag
   * @param clock the clock for all times
   */
  public SellerPriceServiceImpl(SellerPriceRepository prices, ProductRepository products,
      AppUserRepository users, Clock clock) {
    this.prices = prices;
    this.products = products;
    this.users = users;
    this.clock = clock;
  }

  /**
   * Returns the price rows of a seller, sorted by product code.
   *
   * @param sellerId the seller ID
   * @return the rows, may be empty
   */
  @Override
  public List<PriceResponse> listOwn(Long sellerId) {
    return prices.findBySellerIdOrderByProductCodeAsc(sellerId).stream()
        .map(PriceResponse::from)
        .collect(Collectors.toList());
  }

  /**
   * Replaces the price of a seller for one product. The price must be at or above the minimum.
   *
   * @param sellerId the seller ID
   * @param productCode the product code text
   * @param request the new price
   * @return the row after the change
   */
  @Transactional
  @Override
  public PriceResponse set(Long sellerId, String productCode, PriceRequest request) {
    requireSeller(sellerId);
    ProductCode code = ProductCode.parse(productCode);
    Product product = products.findById(code)
        .orElseThrow(() -> new BusinessException(ErrorCode.PRODUCT_NOT_FOUND));
    BigDecimal price = request.getPricePer100g();
    if (price.compareTo(BigDecimal.valueOf(ValidationLimits.PRICE_PER_100G_MAX)) > 0) {
      throw new BusinessException(ErrorCode.VALIDATION_FAILED);
    }
    if (price.compareTo(BigDecimal.valueOf(product.getMinPricePer100g())) < 0) {
      throw new BusinessException(ErrorCode.PRICE_BELOW_MINIMUM);
    }
    prices.upsert(sellerId, code.name(), price.longValueExact(), Instant.now(clock));
    SellerPrice row = prices.findById(new SellerPriceId(sellerId, code))
        .orElseThrow(IllegalStateException::new);
    return PriceResponse.from(row);
  }

  private void requireSeller(Long sellerId) {
    boolean seller = users.findById(sellerId).map(AppUser::isSeller).orElse(false);
    if (!seller) {
      throw new BusinessException(ErrorCode.FORBIDDEN);
    }
  }
}
