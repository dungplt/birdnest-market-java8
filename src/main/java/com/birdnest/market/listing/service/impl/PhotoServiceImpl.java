package com.birdnest.market.listing.service.impl;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.listing.config.CloudinaryProperties;
import com.birdnest.market.listing.dto.PhotoUploadResponse;
import com.birdnest.market.listing.service.PhotoService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Signed direct upload to Cloudinary, and the check of the links that a seller sends back. */
@Service
public class PhotoServiceImpl implements PhotoService {

  private static final Logger LOG = LoggerFactory.getLogger(PhotoServiceImpl.class);
  private static final String FOLDER = "listing-photos/";
  private static final String FORMATS = "jpg,png,webp";
  /** Limits the size and removes Exif, IPTC, and XMP data before Cloudinary stores the file. */
  private static final String TRANSFORMATION = "c_limit,h_1600,w_1600/fl_force_strip";
  private static final String UUID_FORM =
      "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

  private final CloudinaryProperties properties;
  private final AppUserRepository users;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param properties the Cloudinary settings
   * @param users data access for users, to check the caller
   * @param clock the clock for the ticket time
   */
  public PhotoServiceImpl(CloudinaryProperties properties, AppUserRepository users,
      Clock clock) {
    this.properties = properties;
    this.users = users;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  @Override
  public PhotoUploadResponse newUpload(Long sellerId) {
    // The token can be older than a revoke or a lock, so the user row decides.
    AppUser seller = users.findById(sellerId).filter(AppUser::isSeller)
        .orElseThrow(() -> new BusinessException(ErrorCode.FORBIDDEN));
    if (seller.isLocked()) {
      throw new BusinessException(ErrorCode.ACCOUNT_LOCKED);
    }
    if (!properties.isConfigured()) {
      LOG.warn("Photo upload is not available: a Cloudinary setting is empty.");
      throw new BusinessException(ErrorCode.PHOTO_UPLOAD_NOT_AVAILABLE);
    }
    Map<String, String> fields = new LinkedHashMap<>();
    fields.put("allowed_formats", FORMATS);
    fields.put("overwrite", "false");
    fields.put("public_id", FOLDER + sellerId + "/" + UUID.randomUUID());
    fields.put("timestamp", String.valueOf(Instant.now(clock).getEpochSecond()));
    fields.put("transformation", TRANSFORMATION);
    String signature = sign(fields, properties.getApiSecret());
    fields.put("api_key", properties.getApiKey());
    fields.put("signature", signature);
    return new PhotoUploadResponse(
        "https://api.cloudinary.com/v1_1/" + properties.getCloudName() + "/image/upload", fields);
  }

  @Override
  public void checkLinks(Long sellerId, List<String> links, Collection<String> current) {
    Pattern own = properties.isConfigured() ? ownLink(sellerId) : null;
    for (String link : links) {
      boolean known = current.contains(link);
      if (link == null || (!known && (own == null || !own.matcher(link).matches()))) {
        throw new BusinessException(ErrorCode.PHOTO_LINK_INVALID);
      }
    }
  }

  private Pattern ownLink(Long sellerId) {
    return Pattern.compile("https://res\\.cloudinary\\.com/"
        + Pattern.quote(properties.getCloudName()) + "/image/upload/v[0-9]{1,12}/" + FOLDER
        + sellerId + "/" + UUID_FORM + "\\.(jpg|png|webp)");
  }

  /**
   * Signs upload parameters as Cloudinary asks: SHA-256 in hex of the parameters sorted by name,
   * followed by the API secret.
   */
  static String sign(Map<String, String> parameters, String secret) {
    String text = new TreeMap<>(parameters).entrySet().stream()
        .map(entry -> entry.getKey() + "=" + entry.getValue())
        .collect(Collectors.joining("&"));
    MessageDigest digest;
    try {
      digest = MessageDigest.getInstance("SHA-256");
    } catch (NoSuchAlgorithmException ex) {
      throw new IllegalStateException(ex);
    }
    StringBuilder hex = new StringBuilder();
    for (byte value : digest.digest((text + secret).getBytes(StandardCharsets.UTF_8))) {
      hex.append(String.format("%02x", value));
    }
    return hex.toString();
  }
}
