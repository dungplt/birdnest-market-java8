package com.birdnest.market.listing.service.impl;

import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.listing.dto.PromotionRequest;
import com.birdnest.market.listing.dto.PromotionResponse;
import com.birdnest.market.listing.dto.SpecialTagRequest;
import com.birdnest.market.listing.entity.Listing;
import com.birdnest.market.listing.entity.ListingTag;
import com.birdnest.market.listing.entity.PromotionChange;
import com.birdnest.market.listing.entity.Tag;
import com.birdnest.market.listing.repository.ListingRepository;
import com.birdnest.market.listing.repository.PromotionChangeRepository;
import com.birdnest.market.listing.repository.TagRepository;
import com.birdnest.market.listing.service.PromotionService;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Promotion of a post by an ADMIN. The write locks the seller row before it loads the post, as
 * each write of a post does, so a seller edit cannot write back an old priority.
 */
@Service
public class PromotionServiceImpl implements PromotionService {

  private static final String ADMIN_ONLY = "hasRole('ADMIN')";

  private final ListingRepository listings;
  private final AppUserRepository users;
  private final TagRepository tags;
  private final PromotionChangeRepository changes;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param listings data access for posts
   * @param users data access for users, to lock the seller row
   * @param tags data access for tags
   * @param changes data access for the records of the changes
   * @param clock the clock for all times
   */
  public PromotionServiceImpl(ListingRepository listings, AppUserRepository users,
      TagRepository tags, PromotionChangeRepository changes, Clock clock) {
    this.changes = changes;
    this.listings = listings;
    this.users = users;
    this.tags = tags;
    this.clock = clock;
  }

  @PreAuthorize(ADMIN_ONLY)
  @Transactional(readOnly = true)
  @Override
  public PromotionResponse get(Long listingId) {
    sellerOf(listingId);
    return new PromotionResponse(listingId, load(listingId), Instant.now(clock));
  }

  @PreAuthorize(ADMIN_ONLY)
  @Transactional
  @Override
  public PromotionResponse update(Long adminId, Long listingId, PromotionRequest request) {
    Instant now = Instant.now(clock);
    int priority = request.getPriority().intValueExact();
    Instant priorityEndsAt = checkedEnd(request.getPriorityEndsAt(), now);
    if (priority == 0 && priorityEndsAt != null) {
      throw new BusinessException(ErrorCode.VALIDATION_FAILED);
    }
    Map<String, Instant> wanted = wantedTags(request.getSpecialTags(), now);

    users.lockById(sellerOf(listingId)).orElseThrow(IllegalStateException::new);
    Listing post = load(listingId);
    final String before = textOf(post);
    replaceSpecialTags(post, wanted);
    post.setPriority(priority);
    post.setPriorityEndsAt(priorityEndsAt);
    String after = textOf(post);
    if (!after.equals(before)) {
      // Taken after the lock, so the records of one post are in the order of their times.
      changes.save(PromotionChange.ofPost(Instant.now(clock).truncatedTo(ChronoUnit.MICROS),
          adminId, listingId, before, after));
    }
    return new PromotionResponse(listingId, post, now);
  }

  private Long sellerOf(Long listingId) {
    return listings.findSellerIdById(listingId)
        .orElseThrow(() -> new BusinessException(ErrorCode.LISTING_NOT_FOUND));
  }

  private Listing load(Long listingId) {
    return listings.findById(listingId)
        .orElseThrow(() -> new BusinessException(ErrorCode.LISTING_NOT_FOUND));
  }

  /** An end is later than now and not too far ahead. Null means no end. */
  private static Instant checkedEnd(OffsetDateTime end, Instant now) {
    Instant instant = RequestTimes.checked(end, now);
    if (instant != null && !instant.isAfter(now)) {
      throw new BusinessException(ErrorCode.VALIDATION_FAILED);
    }
    return instant;
  }

  /** Checks the items and stops at the first wrong one. The value of the map is the end. */
  private static Map<String, Instant> wantedTags(List<SpecialTagRequest> items, Instant now) {
    Map<String, Instant> wanted = new LinkedHashMap<>();
    for (SpecialTagRequest item : items) {
      if (item == null || item.getCode() == null || wanted.containsKey(item.getCode())) {
        throw new BusinessException(ErrorCode.VALIDATION_FAILED);
      }
      wanted.put(item.getCode(), checkedEnd(item.getEndsAt(), now));
    }
    return wanted;
  }

  /**
   * Sets the special tags, also the ended and switched-off ones. A row that stays is updated in
   * place, so no key is inserted twice.
   */
  private void replaceSpecialTags(Listing post, Map<String, Instant> wanted) {
    // Compared in Java: no text of the request reaches a query.
    Map<String, Tag> known = tags.findAll().stream()
        .collect(Collectors.toMap(Tag::getCode, tag -> tag));
    for (String code : wanted.keySet()) {
      Tag tag = known.get(code);
      if (tag == null) {
        throw new BusinessException(ErrorCode.TAG_NOT_FOUND);
      }
      if (!tag.isSpecial()) {
        throw new BusinessException(ErrorCode.TAG_NOT_SPECIAL);
      }
    }
    post.getTags().removeIf(
        row -> row.getTag().isSpecial() && !wanted.containsKey(row.getTag().getCode()));
    Map<String, ListingTag> present = new HashMap<>();
    post.getTags().forEach(row -> present.put(row.getTag().getCode(), row));
    wanted.forEach((code, end) -> {
      ListingTag row = present.get(code);
      if (row == null) {
        post.getTags().add(new ListingTag(post, known.get(code), end));
      } else {
        row.setEndsAt(end);
      }
    });
  }

  /** The values of a promotion in the record of a change, also the ended tag rows. */
  private static String textOf(Listing post) {
    String specialTags = post.getTags().stream()
        .filter(row -> row.getTag().isSpecial())
        .sorted(Comparator.comparing((ListingTag row) -> row.getTag().getCode()))
        .map(row -> row.getTag().getCode() + "(endsAt=" + row.getEndsAt() + ")")
        .collect(Collectors.joining(", "));
    return "priority=" + post.getPriority() + ", priorityEndsAt=" + post.getPriorityEndsAt()
        + ", specialTags=[" + specialTags + "]";
  }
}
