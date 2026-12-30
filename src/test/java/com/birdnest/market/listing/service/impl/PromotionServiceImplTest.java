package com.birdnest.market.listing.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.listing.dto.PromotionRequest;
import com.birdnest.market.listing.dto.PromotionResponse;
import com.birdnest.market.listing.dto.SpecialTagRequest;
import com.birdnest.market.listing.entity.Listing;
import com.birdnest.market.listing.entity.ListingTag;
import com.birdnest.market.listing.entity.Tag;
import com.birdnest.market.listing.repository.ListingRepository;
import com.birdnest.market.listing.repository.PromotionChangeRepository;
import com.birdnest.market.listing.repository.TagRepository;
import com.birdnest.market.listing.service.PromotionService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

/** Unit tests of the promotion rules, with mocks and no Spring context. */
class PromotionServiceImplTest {

  private static final Instant NOW = Instant.parse("2027-01-01T00:00:00Z");
  private static final long POST_ID = 1L;
  private static final long SELLER_ID = 2L;
  private static final long ADMIN_ID = 3L;

  private final ListingRepository listings = mock(ListingRepository.class);
  private final AppUserRepository users = mock(AppUserRepository.class);
  private final TagRepository tags = mock(TagRepository.class);
  private final PromotionChangeRepository changes = mock(PromotionChangeRepository.class);
  private final PromotionService service = new PromotionServiceImpl(listings, users, tags,
      changes, Clock.fixed(NOW, ZoneOffset.UTC));

  @Test
  void updateLocksTheSellerBeforeItLoadsThePost() {
    post();

    service.update(ADMIN_ID, POST_ID, request(1));

    InOrder order = inOrder(listings, users);
    order.verify(users).lockById(SELLER_ID);
    order.verify(listings).findById(POST_ID);
  }

  @Test
  void updateKeepsRowsOfKeptTags() {
    Listing post = post();
    Tag featured = tag("FEATURED", true);
    ListingTag kept = new ListingTag(post, featured, NOW);
    ListingTag common = new ListingTag(post, tag("GIFT", false), null);
    post.getTags().add(kept);
    post.getTags().add(common);
    when(tags.findAll()).thenReturn(Collections.singletonList(featured));
    OffsetDateTime end = NOW.plus(Duration.ofMinutes(1)).atOffset(ZoneOffset.UTC);

    final PromotionResponse response =
        service.update(ADMIN_ID, POST_ID, request(1, special("FEATURED", end)));

    assertEquals(Arrays.asList(kept, common), post.getTags());
    assertSame(kept, post.getTags().get(0));
    assertEquals(end.toInstant(), kept.getEndsAt());
    assertEquals(1, response.getPriority());
  }

  @Test
  void endDateOfNowIsRejectedBeforeAnyRead() {
    SpecialTagRequest item = special("FEATURED", NOW.atOffset(ZoneOffset.UTC));

    BusinessException error = assertThrows(BusinessException.class,
        () -> service.update(ADMIN_ID, POST_ID, request(1, item)));

    assertEquals(ErrorCode.VALIDATION_FAILED, error.getErrorCode());
    verify(listings, never()).findSellerIdById(anyLong());
  }

  @Test
  void unknownPostIsNotFound() {
    when(listings.findSellerIdById(POST_ID)).thenReturn(Optional.empty());

    BusinessException error =
        assertThrows(BusinessException.class, () -> service.get(POST_ID));

    assertEquals(ErrorCode.LISTING_NOT_FOUND, error.getErrorCode());
  }

  private Listing post() {
    Listing post = new Listing();
    post.setSellerId(SELLER_ID);
    when(listings.findSellerIdById(POST_ID)).thenReturn(Optional.of(SELLER_ID));
    when(users.lockById(SELLER_ID)).thenReturn(Optional.of(new AppUser()));
    when(listings.findById(POST_ID)).thenReturn(Optional.of(post));
    return post;
  }

  private static PromotionRequest request(int priority, SpecialTagRequest... items) {
    PromotionRequest request = new PromotionRequest();
    request.setPriority(BigDecimal.valueOf(priority));
    request.setSpecialTags(Arrays.asList(items));
    return request;
  }

  private static SpecialTagRequest special(String code, OffsetDateTime endsAt) {
    SpecialTagRequest item = new SpecialTagRequest();
    item.setCode(code);
    item.setEndsAt(endsAt);
    return item;
  }

  private static Tag tag(String code, boolean special) {
    Tag tag = new Tag(code, special);
    tag.setActive(true);
    return tag;
  }
}
