package com.birdnest.market.listing;

import static com.birdnest.market.listing.ListingTestSupport.line;
import static com.birdnest.market.listing.ListingTestSupport.postBody;
import static com.birdnest.market.listing.ListingTestSupport.withImages;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.birdnest.market.common.ApiTestSupport;
import com.birdnest.market.common.PostgresTestBase;
import com.birdnest.market.product.ProductTestSupport;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Flow tests of the listing photos. No step calls Cloudinary. */
class ListingPhotoFlowTest extends PostgresTestBase {

  private static final String UPLOADS_PATH = "/api/seller/photo-uploads";
  private static final String DETAIL_PATH = "/api/listings/{id}";
  private static final long PRICE = 1800000L;
  private static final String IMAGES = "$.images";

  private final MockMvc mockMvc;
  private final ApiTestSupport support;
  private final ListingTestSupport listings;
  private final ProductTestSupport products;
  private final JdbcTemplate jdbcTemplate;

  @Autowired
  ListingPhotoFlowTest(MockMvc mockMvc, ApiTestSupport support, ListingTestSupport listings,
      ProductTestSupport products, JdbcTemplate jdbcTemplate) {
    this.mockMvc = mockMvc;
    this.support = support;
    this.listings = listings;
    this.products = products;
    this.jdbcTemplate = jdbcTemplate;
  }

  @Test
  void sellerUploadsAndCreatesPost() throws Exception {
    String token = stockedSeller();

    // 1. The seller asks for a ticket, and uploads the file to Cloudinary with it.
    String link = upload(token);
    // 2. The seller creates a post with the link: 201, and the database has the row.
    long id = listings.idOf(listings.create(token, withImages(body(), link))
        .andExpect(status().isCreated())
        .andExpect(jsonPath(IMAGES, contains(link))));
    assertEquals(Collections.singletonList(link), rows(id));
    mockMvc.perform(get(DETAIL_PATH, id))
        .andExpect(status().isOk())
        .andExpect(jsonPath(IMAGES, contains(link)));
  }

  @Test
  void sellerReordersAndRemovesPhotos() throws Exception {
    String token = stockedSeller();
    String first = upload(token);
    String second = upload(token);
    long id = listings.idOf(listings.create(token, withImages(body(), first, second))
        .andExpect(status().isCreated()));
    assertEquals(Arrays.asList(first, second), rows(id));

    // 1. Reorder.
    listings.update(token, id, withImages(body(), second, first))
        .andExpect(status().isOk())
        .andExpect(jsonPath(IMAGES, contains(second, first)));
    assertEquals(Arrays.asList(second, first), rows(id));
    // 2. An edit without the field keeps the photos.
    listings.update(token, id, body())
        .andExpect(status().isOk())
        .andExpect(jsonPath(IMAGES, contains(second, first)));
    assertEquals(Arrays.asList(second, first), rows(id));
    // 3. An empty list removes them.
    listings.update(token, id, withImages(body()))
        .andExpect(status().isOk())
        .andExpect(jsonPath(IMAGES, hasSize(0)));
    assertEquals(Collections.emptyList(), rows(id));
    // 4. The visitor sees no photo.
    mockMvc.perform(get(DETAIL_PATH, id))
        .andExpect(status().isOk())
        .andExpect(jsonPath(IMAGES, hasSize(0)));
  }

  /** Gets a ticket and builds the link that Cloudinary would give for its public ID. */
  private String upload(String token) throws Exception {
    String publicId = support.readJson(mockMvc.perform(post(UPLOADS_PATH)
            .header(HttpHeaders.AUTHORIZATION, support.bearer(token)))
        .andExpect(status().isOk())
        .andReturn()).get("fields").get("public_id").asText();
    return "https://res.cloudinary.com/demo-cloud/image/upload/v1/" + publicId + ".jpg";
  }

  private String stockedSeller() throws Exception {
    String token = listings.sellerWithLocation();
    listings.setStock(token, "RAW_NEST", "1000", "G").andExpect(status().isOk());
    return token;
  }

  private static String body() {
    return postBody("Photos", line("RAW_NEST", PRICE, "100", "G"));
  }

  private List<String> rows(long listingId) {
    return jdbcTemplate.queryForList(
        "SELECT url FROM listing_photo WHERE listing_id = ? ORDER BY position", String.class,
        listingId);
  }
}
