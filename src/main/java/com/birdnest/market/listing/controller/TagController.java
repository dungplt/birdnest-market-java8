package com.birdnest.market.listing.controller;

import com.birdnest.market.listing.dto.TagResponse;
import com.birdnest.market.listing.service.TagService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The public tag list. No login is needed. */
@RestController
@RequestMapping("/api/tags")
public class TagController {

  private final TagService tagService;

  /**
   * Creates the controller.
   *
   * @param tagService the tag logic
   */
  public TagController(TagService tagService) {
    this.tagService = tagService;
  }

  /**
   * Lists the tags that are open.
   *
   * @return the tags, special first, then by code
   */
  @GetMapping
  public List<TagResponse> list() {
    return tagService.listActive();
  }
}
