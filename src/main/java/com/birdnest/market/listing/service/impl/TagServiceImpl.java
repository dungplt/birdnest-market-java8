package com.birdnest.market.listing.service.impl;

import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.listing.dto.AdminTagResponse;
import com.birdnest.market.listing.dto.TagRequest;
import com.birdnest.market.listing.dto.TagResponse;
import com.birdnest.market.listing.dto.TagUpdateRequest;
import com.birdnest.market.listing.entity.PromotionChange;
import com.birdnest.market.listing.entity.Tag;
import com.birdnest.market.listing.repository.PromotionChangeRepository;
import com.birdnest.market.listing.repository.TagRepository;
import com.birdnest.market.listing.service.TagService;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The tag list: everybody reads the tags that are open, an ADMIN manages all of them. */
@Service
public class TagServiceImpl implements TagService {

  private static final String ADMIN_ONLY = "hasRole('ADMIN')";

  private final TagRepository tags;
  private final PromotionChangeRepository changes;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param tags data access for the tags
   * @param changes data access for the records of the changes
   * @param clock the clock for all times
   */
  public TagServiceImpl(TagRepository tags, PromotionChangeRepository changes, Clock clock) {
    this.tags = tags;
    this.changes = changes;
    this.clock = clock;
  }

  @Override
  public List<TagResponse> listActive() {
    Instant now = Instant.now(clock);
    return tags.findAll().stream()
        .filter(tag -> tag.isOpenAt(now))
        .sorted(tags.displayOrder())
        .map(TagResponse::new)
        .collect(Collectors.toList());
  }

  @PreAuthorize(ADMIN_ONLY)
  @Override
  public List<AdminTagResponse> listAll() {
    return tags.findAll().stream()
        .sorted(Tag.ADMIN_ORDER)
        .map(AdminTagResponse::new)
        .collect(Collectors.toList());
  }

  @PreAuthorize(ADMIN_ONLY)
  @Transactional
  @Override
  public AdminTagResponse create(Long adminId, TagRequest request) {
    final Instant now = Instant.now(clock);
    Tag tag = new Tag(request.getCode(), request.getSpecial());
    tag.setNameVi(request.getNameVi());
    tag.setNameEn(request.getNameEn());
    tag.setActive(true);
    setPeriod(tag, request.getStartsAt(), request.getEndsAt(), now);
    int added = tags.insertIfAbsent(tag.getCode(), tag.getNameVi(), tag.getNameEn(),
        tag.isSpecial(), tag.getStartsAt(), tag.getEndsAt());
    if (added == 0) {
      throw new BusinessException(ErrorCode.TAG_EXISTS);
    }
    changes.save(PromotionChange.ofTag(now.truncatedTo(ChronoUnit.MICROS), adminId,
        tag.getCode(), null, textOf(tag)));
    return new AdminTagResponse(tag);
  }

  @PreAuthorize(ADMIN_ONLY)
  @Transactional
  @Override
  public AdminTagResponse update(Long adminId, String code, TagUpdateRequest request) {
    // Compared in Java: no text of the request reaches a query, so a NUL gives "not found".
    Tag tag = tags.lockAll().stream()
        .filter(row -> row.getCode().equals(code))
        .findFirst()
        .orElseThrow(() -> new BusinessException(ErrorCode.TAG_NOT_FOUND));
    // Taken after the lock, so the records of one tag are in the order of their times.
    Instant now = Instant.now(clock);
    final String before = textOf(tag);
    setPeriod(tag, request.getStartsAt(), request.getEndsAt(), now);
    tag.setNameVi(request.getNameVi());
    tag.setNameEn(request.getNameEn());
    tag.setActive(request.getActive());
    String after = textOf(tag);
    if (!after.equals(before)) {
      changes.save(PromotionChange.ofTag(now.truncatedTo(ChronoUnit.MICROS), adminId, code,
          before, after));
    }
    return new AdminTagResponse(tag);
  }

  /** With both dates, the end is later than the start. */
  private static void setPeriod(Tag tag, OffsetDateTime startsAt, OffsetDateTime endsAt,
      Instant now) {
    Instant start = RequestTimes.checked(startsAt, now);
    Instant end = RequestTimes.checked(endsAt, now);
    if (start != null && end != null && !end.isAfter(start)) {
      throw new BusinessException(ErrorCode.VALIDATION_FAILED);
    }
    tag.setPeriod(start, end);
  }

  /** The values of a tag in the record of a change. */
  private static String textOf(Tag tag) {
    return "nameVi=" + quoted(tag.getNameVi()) + ", nameEn=" + quoted(tag.getNameEn())
        + ", special=" + tag.isSpecial() + ", active=" + tag.isActive()
        + ", startsAt=" + tag.getStartsAt() + ", endsAt=" + tag.getEndsAt();
  }

  /** In quotes, so a name with a comma cannot look like another field. */
  private static String quoted(String name) {
    return '"' + name.replace("\\", "\\\\").replace("\"", "\\\"") + '"';
  }
}
