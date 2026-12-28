package com.birdnest.market.listing.service.impl;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.repository.AppUserRepository;
import com.birdnest.market.common.BusinessException;
import com.birdnest.market.common.ErrorCode;
import com.birdnest.market.listing.config.CloudinaryProperties;
import com.birdnest.market.listing.dto.PhotoUploadResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Unit tests of the upload ticket and the link check. All Cloudinary values are made up. */
class PhotoServiceImplTest {

  private static final long SELLER_ID = 12L;
  private static final long NOW_SECONDS = 1798300000L;
  private static final String SECRET = "fake-secret-for-tests";
  private static final String PUBLIC_ID =
      "listing-photos/12/3f0c8a52-6c1e-4b0e-9d3b-0f6f7f0f7a11";
  private static final String UPLOAD =
      "https://res.cloudinary.com/demo-cloud/image/upload/";
  private static final String GOOD = UPLOAD + "v1798300001/" + PUBLIC_ID + ".jpg";
  private static final String TRANSFORMATION = "c_limit,h_1600,w_1600/fl_force_strip";

  private final CloudinaryProperties properties = new CloudinaryProperties();
  private PhotoServiceImpl service;

  @BeforeEach
  void setUp() {
    properties.setCloudName("demo-cloud");
    properties.setApiKey("fake-key");
    properties.setApiSecret(SECRET);
    AppUser seller = new AppUser();
    seller.setSeller(true);
    AppUserRepository users = mock(AppUserRepository.class);
    when(users.findById(SELLER_ID)).thenReturn(Optional.of(seller));
    service = new PhotoServiceImpl(properties, users,
        Clock.fixed(Instant.ofEpochSecond(NOW_SECONDS), ZoneOffset.UTC));
  }

  @Test
  void ticketHoldsTheSignedFields() {
    PhotoUploadResponse ticket = service.newUpload(SELLER_ID);

    assertEquals("https://api.cloudinary.com/v1_1/demo-cloud/image/upload",
        ticket.getUploadUrl());
    Map<String, String> fields = new TreeMap<>(ticket.getFields());
    String signature = fields.remove("signature");
    assertEquals("fake-key", fields.remove("api_key"));
    assertEquals(PhotoServiceImpl.sign(fields, SECRET), signature);
    String publicId = fields.remove("public_id");
    assertTrue(publicId.matches("listing-photos/12/[0-9a-f-]{36}"), publicId);
    Map<String, String> expected = new TreeMap<>();
    expected.put("allowed_formats", "jpg,png,webp");
    expected.put("overwrite", "false");
    expected.put("timestamp", String.valueOf(NOW_SECONDS));
    expected.put("transformation", TRANSFORMATION);
    assertEquals(expected, fields);
  }

  @Test
  void signatureMatchesKnownValue() {
    // Not in the order of the names: the code must sort them.
    Map<String, String> fields = new LinkedHashMap<>();
    fields.put("transformation", TRANSFORMATION);
    fields.put("timestamp", String.valueOf(NOW_SECONDS));
    fields.put("public_id", PUBLIC_ID);
    fields.put("overwrite", "false");
    fields.put("allowed_formats", "jpg,png,webp");

    // Made with sha256sum from the sorted text and the fake secret.
    assertEquals("0b32d4c9b549be025f543e9c8aa98c77d60c46b356c5b2bb64791e87aa9530ea",
        PhotoServiceImpl.sign(fields, SECRET));
  }

  @Test
  void eachTicketHasItsOwnName() {
    assertNotEquals(service.newUpload(SELLER_ID).getFields().get("public_id"),
        service.newUpload(SELLER_ID).getFields().get("public_id"));
  }

  @Test
  void ticketWithoutSettingsIsNotAvailable() {
    for (Runnable emptyOne : settingsToEmpty()) {
      setUp();
      emptyOne.run();
      BusinessException error =
          assertThrows(BusinessException.class, () -> service.newUpload(SELLER_ID));
      assertEquals(ErrorCode.PHOTO_UPLOAD_NOT_AVAILABLE, error.getErrorCode());
    }
  }

  @Test
  void ownLinkIsAccepted() {
    for (String type : Arrays.asList("jpg", "png", "webp")) {
      assertDoesNotThrow(() -> check(UPLOAD + "v123456789012/" + PUBLIC_ID + "." + type));
    }
  }

  @Test
  void otherLinksAreRefused() {
    List<String> links = new ArrayList<>(Arrays.asList(
        GOOD.replace("https:", "http:"),
        GOOD.replace("res.cloudinary.com", "res.example.com"),
        GOOD.replace("res.cloudinary.com", "resXcloudinary.com"),
        GOOD.replace("demo-cloud", "other-cloud"),
        GOOD.replace("listing-photos/12/", "listing-photos/13/"),
        GOOD.replace("listing-photos/12/", "listing-photos/120/"),
        GOOD.replace("/upload/", "/upload/c_fill,w_10/"),
        GOOD + "?a=1",
        GOOD + "#a",
        GOOD.replace("listing-photos/12/", "listing-photos/12/../12/"),
        GOOD.replace(".jpg", ".svg"),
        GOOD.replace("v1798300001/", ""),
        GOOD.replace("v1798300001", "v1234567890123"),
        GOOD + "\n",
        "x" + GOOD,
        UPLOAD + "v1/listing-photos/12/abc.jpg",
        ""));

    for (String link : links) {
      BusinessException error =
          assertThrows(BusinessException.class, () -> check(link), link);
      assertEquals(ErrorCode.PHOTO_LINK_INVALID, error.getErrorCode(), link);
    }
  }

  @Test
  void linkIsRefusedWithoutSettings() {
    for (Runnable emptyOne : settingsToEmpty()) {
      setUp();
      emptyOne.run();
      BusinessException error = assertThrows(BusinessException.class, () -> check(GOOD));
      assertEquals(ErrorCode.PHOTO_LINK_INVALID, error.getErrorCode());
      // A photo that the post already has stays.
      assertDoesNotThrow(() -> service.checkLinks(SELLER_ID, Collections.singletonList(GOOD),
          Collections.singletonList(GOOD)));
    }
  }

  private void check(String link) {
    service.checkLinks(SELLER_ID, Collections.singletonList(link), Collections.emptyList());
  }

  private List<Runnable> settingsToEmpty() {
    return Arrays.asList(
        () -> properties.setCloudName(""),
        () -> properties.setApiKey(""),
        () -> properties.setApiSecret(""));
  }
}
