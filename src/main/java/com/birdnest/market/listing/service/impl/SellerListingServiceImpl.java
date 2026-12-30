package com.birdnest.market.listing.service.impl;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.common.PageResponse;
import com.birdnest.market.common.Paging;
import com.birdnest.market.common.Quantities;
import com.birdnest.market.common.ValidationLimits;
import com.birdnest.market.listing.dto.LineRequest;
import com.birdnest.market.listing.dto.PostRequest;
import com.birdnest.market.listing.dto.PostResponse;
import com.birdnest.market.listing.dto.SellerResponse;
import com.birdnest.market.listing.entity.Listing;
import com.birdnest.market.listing.entity.ListingLine;
import com.birdnest.market.listing.entity.ListingTag;
import com.birdnest.market.listing.entity.Tag;
import com.birdnest.market.listing.repository.ListingRepository;
import com.birdnest.market.listing.repository.TagRepository;
import com.birdnest.market.listing.service.ListingViews;
import com.birdnest.market.listing.service.PhotoService;
import com.birdnest.market.listing.service.SellerListingService;
import com.birdnest.market.product.entity.Product;
import com.birdnest.market.product.entity.ProductCode;
import com.birdnest.market.product.entity.SellerPrice;
import com.birdnest.market.product.entity.SellerPriceId;
import com.birdnest.market.product.entity.SellerStock;
import com.birdnest.market.product.entity.SellerStockId;
import com.birdnest.market.product.repository.ProductRepository;
import com.birdnest.market.product.repository.SellerPriceRepository;
import com.birdnest.market.product.repository.SellerStockRepository;
import com.birdnest.market.product.service.StockCommitments;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seller side of the posts. Each write that can break the stock rule locks the seller row first,
 * then reads the totals, then writes. All checks run before any entity changes.
 */
@Service
public class SellerListingServiceImpl implements SellerListingService {

  private final ListingRepository listings;
  private final AppUserRepository users;
  private final SellerStockRepository stocks;
  private final SellerPriceRepository prices;
  private final ProductRepository products;
  private final StockCommitments commitments;
  private final ListingViews views;
  private final Clock clock;
  private final PhotoService photos;
  private final TagRepository tags;

  /**
   * Creates the service.
   *
   * @param listings data access for posts
   * @param users data access for users, to lock the seller row
   * @param stocks data access for seller stock
   * @param prices data access for seller prices
   * @param products data access for products, to read the minimum price
   * @param commitments grams on the switched-on posts of a seller
   * @param views builds the seller block of a post
   * @param clock the clock for all times
   * @param photos checks the photo links
   * @param tags data access for tags
   */
  public SellerListingServiceImpl(ListingRepository listings, AppUserRepository users,
      SellerStockRepository stocks, SellerPriceRepository prices, ProductRepository products,
      StockCommitments commitments, ListingViews views, Clock clock, PhotoService photos,
      TagRepository tags) {
    this.tags = tags;
    this.listings = listings;
    this.users = users;
    this.stocks = stocks;
    this.prices = prices;
    this.products = products;
    this.commitments = commitments;
    this.views = views;
    this.clock = clock;
    this.photos = photos;
  }

  /**
   * Returns one page of the own posts, newest first.
   *
   * @param sellerId the seller ID
   * @param page the page index, or null for 0
   * @param size the page size, or null for the default
   * @return the page of posts
   */
  @Transactional(readOnly = true)
  @Override
  public PageResponse<PostResponse> listOwn(Long sellerId, Integer page, Integer size) {
    SellerResponse block = sellerBlock(sellerId);
    Page<Listing> result = listings.findBySellerId(sellerId,
        Paging.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id")));
    Instant now = Instant.now(clock);
    Comparator<Tag> tagOrder = tags.displayOrder();
    return PageResponse.from(result.map(post -> PostResponse.from(post, block, now, tagOrder)));
  }

  /**
   * Creates a switched-on post. The seller needs a location, and the grams must fit in the free
   * stock of each type.
   *
   * @param sellerId the seller ID
   * @param request the title, description, lines, photos, and common tags
   * @return the post after the change
   */
  @Transactional
  @Override
  public PostResponse create(Long sellerId, PostRequest request) {
    refusePromotion(request);
    if (lockSeller(sellerId).getCommuneCode() == null) {
      throw new BusinessException(ErrorCode.LOCATION_NOT_SET);
    }
    List<ListingLine> planned = plan(sellerId, request.getLines(), Collections.emptyMap());
    checkStock(sellerId, planned, Collections.emptyMap());
    if (request.getImages() != null) {
      photos.checkLinks(sellerId, request.getImages(), Collections.emptyList());
    }
    Instant now = Instant.now(clock);
    final List<Tag> wanted = commonTags(request.getTags(), now);
    Listing post = new Listing();
    post.setSellerId(sellerId);
    post.setTitle(request.getTitle());
    post.setDescription(descriptionOf(request));
    post.setActive(true);
    post.setCreatedAt(now);
    post.setUpdatedAt(now);
    replaceLines(post, planned);
    replacePhotos(post, request.getImages());
    replaceTags(post, wanted, now);
    listings.save(post);
    return PostResponse.from(post, sellerBlock(sellerId), now, tags.displayOrder());
  }

  /**
   * Replaces an own post. A switched-on post must still fit in the free stock. An off post holds
   * no stock, so it is not checked. Without photos or tags in the request, the post keeps them.
   *
   * @param sellerId the seller ID
   * @param listingId the post ID
   * @param request the new title, description, lines, photos, and common tags
   * @return the post after the change
   */
  @Transactional
  @Override
  public PostResponse update(Long sellerId, Long listingId, PostRequest request) {
    refusePromotion(request);
    lockSeller(sellerId);
    Listing post = findOwn(sellerId, listingId);
    Map<ProductCode, ListingLine> current = linesByCode(post);
    List<ListingLine> planned = plan(sellerId, request.getLines(), current);
    if (post.isActive()) {
      checkStock(sellerId, planned, current);
    }
    if (request.getImages() != null) {
      photos.checkLinks(sellerId, request.getImages(), post.getPhotos());
    }
    Instant now = Instant.now(clock);
    final List<Tag> wanted = commonTags(request.getTags(), now);
    post.setTitle(request.getTitle());
    post.setDescription(descriptionOf(request));
    post.setUpdatedAt(now);
    replaceLines(post, planned);
    replacePhotos(post, request.getImages());
    replaceTags(post, wanted, now);
    return PostResponse.from(post, sellerBlock(sellerId), now, tags.displayOrder());
  }

  /**
   * Switches an own post. Switching on checks the free stock of each line. Switching off has no
   * check.
   *
   * @param sellerId the seller ID
   * @param listingId the post ID
   * @param active the new state
   * @return the post after the change
   */
  @Transactional
  @Override
  public PostResponse setActive(Long sellerId, Long listingId, boolean active) {
    lockSeller(sellerId);
    Listing post = findOwn(sellerId, listingId);
    if (active && !post.isActive()) {
      checkStock(sellerId, post.getLines(), Collections.emptyMap());
    }
    post.setActive(active);
    Instant now = Instant.now(clock);
    post.setUpdatedAt(now);
    return PostResponse.from(post, sellerBlock(sellerId), now, tags.displayOrder());
  }

  /**
   * Checks the lines and builds the new line entities. The price of a line without a price is the
   * current price of the line, or else the seller price of the type.
   */
  private List<ListingLine> plan(Long sellerId, List<LineRequest> requests,
      Map<ProductCode, ListingLine> current) {
    List<ListingLine> planned = new ArrayList<>();
    for (LineRequest line : requests) {
      ProductCode code = ProductCode.parse(line.getProductCode());
      long grams = Quantities.toGrams(line.getQuantity().getAmount(),
          line.getQuantity().getUnit());
      long price = priceOf(sellerId, code, line.getPricePer100g(), current.get(code));
      planned.add(new ListingLine(code, price, grams));
    }
    return planned;
  }

  private long priceOf(Long sellerId, ProductCode code, BigDecimal requested,
      ListingLine current) {
    if (requested == null) {
      if (current != null) {
        return current.getPricePer100g();
      }
      return prices.findById(new SellerPriceId(sellerId, code))
          .map(SellerPrice::getPricePer100g)
          .orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_FAILED));
    }
    if (requested.compareTo(BigDecimal.valueOf(ValidationLimits.PRICE_PER_100G_MAX)) > 0) {
      throw new BusinessException(ErrorCode.VALIDATION_FAILED);
    }
    Product product = products.findById(code)
        .orElseThrow(() -> new BusinessException(ErrorCode.PRODUCT_NOT_FOUND));
    if (requested.compareTo(BigDecimal.valueOf(product.getMinPricePer100g())) < 0) {
      throw new BusinessException(ErrorCode.PRICE_BELOW_MINIMUM);
    }
    return requested.longValueExact();
  }

  /**
   * Checks that the grams of each line fit. The free stock is the stock minus the grams of the
   * other switched-on posts. The counted lines are the current lines of the post being changed,
   * so their grams are removed from the committed grams before the check.
   */
  private void checkStock(Long sellerId, List<ListingLine> lines,
      Map<ProductCode, ListingLine> counted) {
    for (ListingLine line : lines) {
      ProductCode code = line.getProductCode();
      ListingLine own = counted.get(code);
      long ownGrams = own == null ? 0L : own.getGrams();
      long others = commitments.committedGrams(sellerId, code) - ownGrams;
      long free = stockOf(sellerId, code) - others;
      if (line.getGrams() > free) {
        throw new BusinessException(ErrorCode.FREE_STOCK_NOT_ENOUGH);
      }
    }
  }

  private long stockOf(Long sellerId, ProductCode code) {
    return stocks.findById(new SellerStockId(sellerId, code))
        .map(SellerStock::getGrams)
        .orElse(0L);
  }

  /**
   * Sets the lines of a post. An existing type is updated in place, so no key is inserted twice.
   */
  private static void replaceLines(Listing post, List<ListingLine> planned) {
    Map<ProductCode, ListingLine> current = linesByCode(post);
    Set<ProductCode> wanted = planned.stream()
        .map(ListingLine::getProductCode)
        .collect(Collectors.toSet());
    post.getLines().removeIf(line -> !wanted.contains(line.getProductCode()));
    for (ListingLine line : planned) {
      ListingLine row = current.get(line.getProductCode());
      if (row == null) {
        line.setListing(post);
        post.getLines().add(line);
      } else {
        row.setPricePer100g(line.getPricePer100g());
        row.setGrams(line.getGrams());
      }
    }
  }

  /** Sets the photos of a post. Null keeps them. */
  private static void replacePhotos(Listing post, List<String> images) {
    if (images != null) {
      post.getPhotos().clear();
      post.getPhotos().addAll(images);
    }
  }

  /**
   * Returns the tags of the codes, or null when there are no codes. A seller can set only common
   * tags that are open.
   */
  private List<Tag> commonTags(List<String> codes, Instant now) {
    if (codes == null) {
      return null;
    }
    // Compared in Java: no text of the request reaches a query.
    Map<String, Tag> known = tags.findAll().stream()
        .collect(Collectors.toMap(Tag::getCode, tag -> tag));
    List<Tag> wanted = new ArrayList<>();
    for (String code : codes) {
      Tag tag = known.get(code);
      if (tag == null || !tag.isOpenAt(now)) {
        throw new BusinessException(ErrorCode.TAG_NOT_FOUND);
      }
      if (tag.isSpecial()) {
        throw new BusinessException(ErrorCode.TAG_ADMIN_ONLY);
      }
      wanted.add(tag);
    }
    return wanted;
  }

  /**
   * Sets the common tags that are open. Null keeps them. Special tags and tags that are not open
   * stay. A row that stays is not added again, so no key is inserted twice.
   */
  private static void replaceTags(Listing post, List<Tag> wanted, Instant now) {
    if (wanted == null) {
      return;
    }
    Set<String> codes = wanted.stream().map(Tag::getCode).collect(Collectors.toSet());
    post.getTags().removeIf(row -> !row.getTag().isSpecial() && row.getTag().isOpenAt(now)
        && !codes.contains(row.getTag().getCode()));
    Set<String> present = post.getTags().stream()
        .map(row -> row.getTag().getCode())
        .collect(Collectors.toSet());
    wanted.stream()
        .filter(tag -> !present.contains(tag.getCode()))
        .forEach(tag -> post.getTags().add(new ListingTag(post, tag, null)));
  }

  private static Map<ProductCode, ListingLine> linesByCode(Listing post) {
    return post.getLines().stream()
        .collect(Collectors.toMap(ListingLine::getProductCode, line -> line));
  }

  private SellerResponse sellerBlock(Long sellerId) {
    AppUser seller = users.findById(sellerId)
        .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
    return views.seller(seller);
  }

  /** Locks the seller row. It is the first statement of a write. Returns the locked user. */
  private AppUser lockSeller(Long sellerId) {
    return users.lockById(sellerId).filter(AppUser::isSeller)
        .orElseThrow(() -> new BusinessException(ErrorCode.FORBIDDEN));
  }

  private Listing findOwn(Long sellerId, Long listingId) {
    return listings.findByIdAndSellerId(listingId, sellerId)
        .orElseThrow(() -> new BusinessException(ErrorCode.LISTING_NOT_FOUND));
  }

  private static void refusePromotion(PostRequest request) {
    if (request.hasPromotion()) {
      throw new BusinessException(ErrorCode.PROMOTION_ADMIN_ONLY);
    }
  }

  private static String descriptionOf(PostRequest request) {
    return request.getDescription() == null ? "" : request.getDescription();
  }
}
