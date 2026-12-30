package com.birdnest.market.listing.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.listing.dto.AdminTagResponse;
import com.birdnest.market.listing.dto.TagRequest;
import com.birdnest.market.listing.dto.TagResponse;
import com.birdnest.market.listing.dto.TagUpdateRequest;
import com.birdnest.market.listing.entity.Tag;
import com.birdnest.market.listing.repository.PromotionChangeRepository;
import com.birdnest.market.listing.repository.TagRepository;
import com.birdnest.market.listing.service.TagService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** Unit tests of the tag list rules, with mocks and no Spring context. */
class TagServiceImplTest {

  private static final Instant NOW = Instant.parse("2027-01-01T00:00:00Z");
  private static final long ADMIN_ID = 3L;

  private final TagRepository tags = mock(TagRepository.class);
  private final PromotionChangeRepository changes = mock(PromotionChangeRepository.class);
  private final TagService service = new TagServiceImpl(tags, changes,
      Clock.fixed(NOW, ZoneOffset.UTC));

  @Test
  void activeListHasSpecialFirstThenByUseAndNoSwitchedOffTag() {
    when(tags.findAll()).thenReturn(Arrays.asList(
        tag("B", false, true), tag("Z", true, true), tag("A", false, false),
        tag("C", false, true), tag("D", false, true)));
    when(tags.countPosts()).thenReturn(
        Collections.singletonList(new Object[] {"C", 1L}));
    when(tags.displayOrder()).thenCallRealMethod();

    List<String> codes = service.listActive().stream()
        .map(TagResponse::getCode)
        .collect(Collectors.toList());

    assertEquals(Arrays.asList("Z", "C", "B", "D"), codes);
  }

  @Test
  void createRefusesExistingCode() {
    when(tags.insertIfAbsent("GIFT", "Ten", "Name", false, null, null)).thenReturn(0);
    TagRequest request = new TagRequest();
    request.setCode("GIFT");
    request.setNameVi("Ten");
    request.setNameEn("Name");
    request.setSpecial(false);

    BusinessException error =
        assertThrows(BusinessException.class, () -> service.create(ADMIN_ID, request));

    assertEquals(ErrorCode.TAG_EXISTS, error.getErrorCode());
  }

  @Test
  void updateChangesNamesAndSwitchOnly() {
    when(tags.lockAll()).thenReturn(Arrays.asList(tag("GIFT", true, true)));

    AdminTagResponse response = service.update(ADMIN_ID, "GIFT", change());

    assertEquals("Moi", response.getNameVi());
    assertEquals("New", response.getNameEn());
    assertEquals("GIFT", response.getCode());
    assertFalse(response.isActive());
  }

  @Test
  void updateRefusesUnknownCode() {
    when(tags.lockAll()).thenReturn(Arrays.asList(tag("GIFT", false, true)));

    BusinessException error =
        assertThrows(BusinessException.class, () -> service.update(ADMIN_ID, "gift", change()));

    assertEquals(ErrorCode.TAG_NOT_FOUND, error.getErrorCode());
  }

  private static TagUpdateRequest change() {
    TagUpdateRequest request = new TagUpdateRequest();
    request.setNameVi("Moi");
    request.setNameEn("New");
    request.setActive(false);
    return request;
  }

  private static Tag tag(String code, boolean special, boolean active) {
    Tag tag = new Tag(code, special);
    tag.setNameVi("Ten");
    tag.setNameEn("Name");
    tag.setActive(active);
    return tag;
  }
}
