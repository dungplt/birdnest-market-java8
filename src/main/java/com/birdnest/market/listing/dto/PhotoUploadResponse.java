package com.birdnest.market.listing.dto;

import java.util.Map;

/** An upload ticket: the address, and the form fields that the browser sends with the file. */
public class PhotoUploadResponse {

  private final String uploadUrl;
  private final Map<String, String> fields;

  /**
   * Creates the ticket.
   *
   * @param uploadUrl the upload address of Cloudinary
   * @param fields the form fields, with the signature
   */
  public PhotoUploadResponse(String uploadUrl, Map<String, String> fields) {
    this.uploadUrl = uploadUrl;
    this.fields = fields;
  }

  public String getUploadUrl() {
    return uploadUrl;
  }

  public Map<String, String> getFields() {
    return fields;
  }
}
