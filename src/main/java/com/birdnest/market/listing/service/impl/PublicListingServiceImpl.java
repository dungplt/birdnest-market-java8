package com.birdnest.market.listing.service.impl;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.common.PageResponse;
import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.listing.dto.PostFilter;
import com.birdnest.market.listing.dto.PostResponse;
import com.birdnest.market.listing.dto.PostSort;
import com.birdnest.market.listing.dto.SellerResponse;
import com.birdnest.market.listing.dto.StoreResponse;
import com.birdnest.market.listing.dto.StoreSellerResponse;
import com.birdnest.market.listing.dto.SummaryResponse;
import com.birdnest.market.listing.entity.Listing;
import com.birdnest.market.listing.entity.ListingLine;
import com.birdnest.market.listing.repository.ListingRepository;
import com.birdnest.market.listing.repository.PublicPostSpecification;
import com.birdnest.market.listing.service.ListingViews;
import com.birdnest.market.listing.service.PublicListingService;
import com.birdnest.market.location.entity.Province;
import com.birdnest.market.location.repository.ProvinceRepository;
import com.birdnest.market.product.entity.ProductCode;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Public side of the posts. Lists load the lines, the sellers, the names, and the locations in a
 * few queries for the whole page. No phone, street address, or personal name is returned.
 */
@Service
public class PublicListingServiceImpl implements PublicListingService {

  /** White space and control characters split a search text into words. */
  private static final Pattern WORD_BREAK = Pattern.compile("[\\p{IsWhite_Space}\\p{Cc}]+");

  private final ListingRepository listings;
  private final AppUserRepository users;
  private final ListingViews views;
  private final ProvinceRepository provinces;

  /**
   * Creates the service.
   *
   * @param listings data access for posts, and the batch queries of the lists
   * @param users data access for users, to read the sellers
   * @param views builds the seller blocks, with the batch loading of the names and locations
   * @param provinces data access for provinces, to check the province filter
   */
  public PublicListingServiceImpl(ListingRepository listings, AppUserRepository users,
      ListingViews views, ProvinceRepository provinces) {
    this.listings = listings;
    this.users = users;
    this.views = views;
    this.provinces = provinces;
  }

  @Transactional(readOnly = true)
  @Override
  public PageResponse<SummaryResponse> list(PostFilter filter, Integer page, Integer size) {
    ProductCode code = codeOf(filter.getProductCode());
    PageRequest pageable = pageOf(page, size);
    Page<Listing> found = listings.findAll(
        PublicPostSpecification.of(null, code, wordsOf(filter.getQuery()),
            knownProvinces(filter.getProvinceCodes()), sortOf(filter.getSort())),
        pageable);
    return toPage(found, summaries(found.getContent()));
  }

  @Transactional(readOnly = true)
  @Override
  public PostResponse detail(Long listingId) {
    Listing post = listings.findPublicById(listingId)
        .orElseThrow(() -> new BusinessException(ErrorCode.LISTING_NOT_FOUND));
    AppUser seller = users.findById(post.getSellerId()).orElseThrow(IllegalStateException::new);
    return PostResponse.from(post, views.seller(seller));
  }

  @Transactional(readOnly = true)
  @Override
  public StoreResponse store(Long sellerId, String productCode, PostSort sort, Integer page,
      Integer size) {
    ProductCode code = codeOf(productCode);
    PageRequest pageable = pageOf(page, size);
    AppUser seller = users.findById(sellerId)
        .filter(user -> user.isSeller() && !user.isLocked())
        .orElseThrow(() -> new BusinessException(ErrorCode.STORE_NOT_FOUND));
    Page<Listing> found = listings.findAll(
        PublicPostSpecification.of(sellerId, code, Collections.emptyList(),
            Collections.emptyList(), sortOf(sort)),
        pageable);
    StoreSellerResponse storeSeller = new StoreSellerResponse(views.seller(seller),
        seller.getCreatedAt(), listings.countBySellerIdAndActiveTrue(sellerId));
    return new StoreResponse(storeSeller, toPage(found, summaries(found.getContent())));
  }

  private static ProductCode codeOf(String text) {
    return text == null ? null : ProductCode.parse(text);
  }

  private static PostSort sortOf(PostSort sort) {
    return sort == null ? PostSort.NEWEST : sort;
  }

  private static List<String> wordsOf(String query) {
    if (query == null) {
      return Collections.emptyList();
    }
    return WORD_BREAK.splitAsStream(query)
        .filter(word -> !word.isEmpty())
        .collect(Collectors.toList());
  }

  private List<String> knownProvinces(List<String> codes) {
    if (codes == null || codes.isEmpty()) {
      return Collections.emptyList();
    }
    // Compares in Java: a text with a NUL character must not reach the database.
    Set<String> known = provinces.findAll().stream()
        .map(Province::getCode)
        .collect(Collectors.toSet());
    if (!known.containsAll(codes)) {
      throw new BusinessException(ErrorCode.LOCATION_INVALID);
    }
    // A repeated code must not make the query longer.
    return codes.stream().distinct().collect(Collectors.toList());
  }

  /**
   * Builds the summaries of the posts with a fixed number of queries. The posts are loaded in
   * the caller's transaction, so the lines and the sellers come in one query each.
   */
  private List<SummaryResponse> summaries(List<Listing> posts) {
    if (posts.isEmpty()) {
      return Collections.emptyList();
    }
    List<Long> ids = posts.stream().map(Listing::getId).collect(Collectors.toList());
    // Loads the lines into the managed posts. The lines are then read without a query each.
    listings.findWithLinesByIdIn(ids);
    List<AppUser> sellers = users.findAllById(
        posts.stream().map(Listing::getSellerId).distinct().collect(Collectors.toList()));
    Map<Long, SellerResponse> blocks = views.sellers(sellers);
    return posts.stream()
        .map(post -> summaryOf(post, blocks.get(post.getSellerId())))
        .collect(Collectors.toList());
  }

  private static SummaryResponse summaryOf(Listing post, SellerResponse seller) {
    List<ListingLine> lines = post.getLines();
    long priceFrom = lines.stream().mapToLong(ListingLine::getPricePer100g).min().orElse(0L);
    long priceTo = lines.stream().mapToLong(ListingLine::getPricePer100g).max().orElse(0L);
    boolean outOfStock = lines.stream().allMatch(line -> line.getGrams() == 0L);
    return new SummaryResponse(post.getId(), post.getTitle(), priceFrom, priceTo, outOfStock,
        seller);
  }

  private static <T> PageResponse<T> toPage(Page<?> found, List<T> items) {
    return new PageResponse<>(items, found.getNumber(), found.getSize(),
        found.getTotalElements(), found.getTotalPages());
  }

  private static PageRequest pageOf(Integer page, Integer size) {
    int pageIndex = page == null ? ValidationLimits.PAGE_DEFAULT : page;
    int pageSize = size == null ? ValidationLimits.PAGE_SIZE_DEFAULT : size;
    if (pageIndex < ValidationLimits.PAGE_DEFAULT || pageSize < 1
        || pageSize > ValidationLimits.PAGE_SIZE_MAX) {
      throw new BusinessException(ErrorCode.VALIDATION_FAILED);
    }
    // No sort here: PublicPostSpecification sets the order.
    return PageRequest.of(pageIndex, pageSize);
  }
}
