package com.birdnest.market.listing.service.impl;

import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.common.PageResponse;
import com.birdnest.market.common.Paging;
import com.birdnest.market.listing.dto.PromotionChangeResponse;
import com.birdnest.market.listing.entity.PromotionChange;
import com.birdnest.market.listing.repository.PromotionChangeRepository;
import com.birdnest.market.listing.repository.TagRepository;
import com.birdnest.market.listing.service.PromotionChangeService;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads the records of the tag and promotion changes. Only an ADMIN calls it. */
@Service
public class PromotionChangeServiceImpl implements PromotionChangeService {

  private final PromotionChangeRepository changes;
  private final TagRepository tags;

  /**
   * Creates the service.
   *
   * @param changes data access for the records
   * @param tags data access for tags, to check the tag filter
   */
  public PromotionChangeServiceImpl(PromotionChangeRepository changes, TagRepository tags) {
    this.changes = changes;
    this.tags = tags;
  }

  @PreAuthorize("hasRole('ADMIN')")
  @Transactional(readOnly = true)
  @Override
  public PageResponse<PromotionChangeResponse> list(Long listingId, String tagCode, Integer page,
      Integer size) {
    // Compared in Java: a text with a NUL character must not reach the database.
    if (tagCode != null && tags.findAll().stream().noneMatch(t -> t.getCode().equals(tagCode))) {
      throw new BusinessException(ErrorCode.TAG_NOT_FOUND);
    }
    return PageResponse.from(changes
        .findAll(Example.of(PromotionChange.probe(listingId, tagCode)),
            Paging.of(page, size, Sort.by(Sort.Direction.DESC, "id")))
        .map(PromotionChangeResponse::new));
  }
}
