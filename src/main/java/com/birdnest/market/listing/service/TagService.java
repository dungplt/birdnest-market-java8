package com.birdnest.market.listing.service;

import com.birdnest.market.listing.dto.AdminTagResponse;
import com.birdnest.market.listing.dto.TagRequest;
import com.birdnest.market.listing.dto.TagResponse;
import com.birdnest.market.listing.dto.TagUpdateRequest;
import java.util.List;

/** The tag list: everybody reads the tags that are open, an ADMIN manages all of them. */
public interface TagService {

  /**
   * Returns the tags that are open, special first, then by code.
   *
   * @return the tags
   */
  List<TagResponse> listActive();

  /**
   * Returns all tags, special first, then by code. For the ADMIN only.
   *
   * @return the tags
   */
  List<AdminTagResponse> listAll();

  /**
   * Adds a tag that is switched on. For the ADMIN only.
   *
   * @param adminId the ADMIN, for the record of the change
   * @param request the new tag
   * @return the tag
   * @throws com.birdnest.market.common.BusinessException COM-001 when the period is not valid,
   *     or TAG-003 when the code exists
   */
  AdminTagResponse create(Long adminId, TagRequest request);

  /**
   * Changes the names and the period of a tag and switches it. For the ADMIN only.
   *
   * @param adminId the ADMIN, for the record of the change
   * @param code the tag code
   * @param request the new values
   * @return the tag
   * @throws com.birdnest.market.common.BusinessException COM-001 when the period is not valid,
   *     or TAG-001 when the code is unknown
   */
  AdminTagResponse update(Long adminId, String code, TagUpdateRequest request);
}
