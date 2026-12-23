package com.birdnest.market.product.service.impl;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.common.Quantities;
import com.birdnest.market.product.dto.StockRequest;
import com.birdnest.market.product.dto.StockResponse;
import com.birdnest.market.product.entity.ProductCode;
import com.birdnest.market.product.entity.SellerStock;
import com.birdnest.market.product.entity.SellerStockId;
import com.birdnest.market.product.repository.SellerStockRepository;
import com.birdnest.market.product.service.SellerStockService;
import com.birdnest.market.product.service.StockCommitments;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Quantity on hand of each seller for each product. */
@Service
public class SellerStockServiceImpl implements SellerStockService {

  private static final String ADMIN_ONLY = "hasRole('ADMIN')";

  private final SellerStockRepository stocks;
  private final AppUserRepository users;
  private final StockCommitments commitments;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param stocks data access for seller stock
   * @param users data access for users, to lock and read the seller flag
   * @param commitments grams on the switched-on posts of a seller
   * @param clock the clock for all times
   */
  public SellerStockServiceImpl(SellerStockRepository stocks, AppUserRepository users,
      StockCommitments commitments, Clock clock) {
    this.stocks = stocks;
    this.users = users;
    this.commitments = commitments;
    this.clock = clock;
  }

  /**
   * Returns the stock rows of a seller, sorted by product code.
   *
   * @param sellerId the seller ID
   * @return the rows, may be empty
   */
  @Override
  public List<StockResponse> listOwn(Long sellerId) {
    return stocks.findBySellerIdOrderByProductCodeAsc(sellerId).stream()
        .map(StockResponse::from)
        .collect(Collectors.toList());
  }

  /**
   * Replaces the stock of a seller for one product. The seller row is locked first. The new stock
   * may not be below the grams on the switched-on posts.
   *
   * @param sellerId the seller ID
   * @param productCode the product code text
   * @param request the amount and unit
   * @return the row after the change
   */
  @Transactional
  @Override
  public StockResponse set(Long sellerId, String productCode, StockRequest request) {
    requireSeller(sellerId);
    ProductCode code = ProductCode.parse(productCode);
    long grams = Quantities.toGrams(request.getAmount(), request.getUnit());
    if (grams < commitments.committedGrams(sellerId, code)) {
      throw new BusinessException(ErrorCode.STOCK_BELOW_LISTINGS);
    }
    stocks.upsert(sellerId, code.name(), grams, Instant.now(clock));
    SellerStock row = stocks.findById(new SellerStockId(sellerId, code))
        .orElseThrow(IllegalStateException::new);
    return StockResponse.from(row);
  }

  /**
   * Returns the stock rows of any seller. Only an ADMIN may call it.
   *
   * @param userId the user ID
   * @return the rows, may be empty
   */
  @PreAuthorize(ADMIN_ONLY)
  @Override
  public List<StockResponse> listOfSeller(Long userId) {
    if (!users.existsById(userId)) {
      throw new BusinessException(ErrorCode.USER_NOT_FOUND);
    }
    return listOwn(userId);
  }

  /** Locks the seller row. It is the first statement of a write, so the stock rule holds. */
  private void requireSeller(Long sellerId) {
    boolean seller = users.lockById(sellerId).map(AppUser::isSeller).orElse(false);
    if (!seller) {
      throw new BusinessException(ErrorCode.FORBIDDEN);
    }
  }
}
