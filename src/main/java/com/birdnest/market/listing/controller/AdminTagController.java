package com.birdnest.market.listing.controller;

import com.birdnest.market.listing.dto.AdminTagResponse;
import com.birdnest.market.listing.dto.TagRequest;
import com.birdnest.market.listing.dto.TagUpdateRequest;
import com.birdnest.market.listing.service.TagService;
import java.util.List;
import javax.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Admin tools for the tags. Access is limited to ADMIN by the security rules. */
@RestController
@RequestMapping("/api/admin/tags")
public class AdminTagController {

  private final TagService tagService;

  /**
   * Creates the controller.
   *
   * @param tagService the tag logic
   */
  public AdminTagController(TagService tagService) {
    this.tagService = tagService;
  }

  /**
   * Lists all tags.
   *
   * @return the tags, special first, then by code
   */
  @GetMapping
  public List<AdminTagResponse> list() {
    return tagService.listAll();
  }

  /**
   * Adds a tag.
   *
   * @param jwt the access token of the ADMIN
   * @param request the new tag
   * @return the tag, switched on
   */
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public AdminTagResponse create(@AuthenticationPrincipal Jwt jwt,
      @Valid @RequestBody TagRequest request) {
    return tagService.create(Long.valueOf(jwt.getSubject()), request);
  }

  /**
   * Changes the names and the period of a tag and switches it.
   *
   * @param jwt the access token of the ADMIN
   * @param code the tag code
   * @param request the new values
   * @return the tag
   */
  @PutMapping("/{code}")
  public AdminTagResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable String code,
      @Valid @RequestBody TagUpdateRequest request) {
    return tagService.update(Long.valueOf(jwt.getSubject()), code, request);
  }
}
