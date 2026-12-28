package com.birdnest.market.listing.service;

import com.birdnest.market.listing.dto.PhotoUploadResponse;
import java.util.Collection;
import java.util.List;

/** Listing photos. The files are in Cloudinary, and the app keeps only the links. */
public interface PhotoService {

  /**
   * Makes a signed ticket for the upload of one new photo.
   *
   * @param sellerId the user ID of the caller
   * @return the ticket
   */
  PhotoUploadResponse newUpload(Long sellerId);

  /**
   * Checks the photo links of a post. A link passes when the post already has it, or when it is a
   * photo that this seller uploaded.
   *
   * @param sellerId the seller ID
   * @param links the wanted links
   * @param current the links that the post has now
   */
  void checkLinks(Long sellerId, List<String> links, Collection<String> current);
}
