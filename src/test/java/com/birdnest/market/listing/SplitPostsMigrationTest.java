package com.birdnest.market.listing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.birdnest.market.common.PostgresTestBase;
import java.util.List;
import java.util.Map;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * V10 on a database that already has posts with two lines. It uses its own empty database, because
 * the database of the other tests is already at the latest version.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SplitPostsMigrationTest extends PostgresTestBase {

  private static final String DATABASE = "split_posts";
  private static final long SELLER = 1L;
  private static final long BUYER = 2L;
  private static final long TWO_LINE_POST = 1L;
  private static final long ONE_LINE_POST = 2L;
  private static final long ORDER = 1L;
  private static final String RAW = "RAW_NEST";
  private static final String CLEANED = "CLEANED_NEST";
  private static final long SPLIT_RAW_GRAMS = 500L;
  private static final long OTHER_RAW_GRAMS = 300L;
  private static final long RAW_TOTAL_GRAMS = SPLIT_RAW_GRAMS + OTHER_RAW_GRAMS;
  private static final long CLEANED_TOTAL_GRAMS = 200L;
  private static final int POSTS_AFTER = 3;
  private static final String POST_COLUMNS =
      "SELECT seller_id, title, description, active, created_at, updated_at FROM listing"
          + " WHERE id = ?";

  private final Environment environment;

  private JdbcTemplate jdbc;
  private Map<String, Object> oneLinePostBefore;
  private Map<String, Object> twoLinePostBefore;

  @Autowired
  SplitPostsMigrationTest(Environment environment) {
    this.environment = environment;
  }

  @BeforeAll
  void migrateOldData() {
    String url = environment.getRequiredProperty("spring.datasource.url");
    String user = environment.getRequiredProperty("spring.datasource.username");
    String password = environment.getRequiredProperty("spring.datasource.password");
    new JdbcTemplate(new DriverManagerDataSource(url, user, password))
        .execute("CREATE DATABASE " + DATABASE);
    DriverManagerDataSource old = new DriverManagerDataSource(
        url.replaceFirst("/[^/?]+(\\?|$)", "/" + DATABASE + "$1"), user, password);
    Flyway.configure().dataSource(old).target("9").load().migrate();
    jdbc = new JdbcTemplate(old);
    insertOldData();
    oneLinePostBefore = jdbc.queryForMap(POST_COLUMNS, ONE_LINE_POST);
    twoLinePostBefore = jdbc.queryForMap(POST_COLUMNS, TWO_LINE_POST);
    Flyway.configure().dataSource(old).load().migrate();
  }

  @Test
  void splitsPostWithTwoLines() {
    assertEquals(POSTS_AFTER, count("listing"));
    assertEquals(RAW, productOf(TWO_LINE_POST));
    assertEquals(CLEANED, productOf(newPost()));
    assertEquals(twoLinePostBefore, jdbc.queryForMap(POST_COLUMNS, TWO_LINE_POST));
    assertEquals(twoLinePostBefore, jdbc.queryForMap(POST_COLUMNS, newPost()));
    assertEquals(RAW_TOTAL_GRAMS, gramsOf(RAW));
    assertEquals(CLEANED_TOTAL_GRAMS, gramsOf(CLEANED));
  }

  @Test
  void movesCartAndOrderLines() {
    for (String table : new String[] {"cart_item", "order_line"}) {
      String sql = "SELECT listing_id FROM " + table + " WHERE product_code = ?";
      assertEquals(TWO_LINE_POST, jdbc.queryForObject(sql, Long.class, RAW), table);
      assertEquals(newPost(), jdbc.queryForObject(sql, Long.class, CLEANED), table);
    }
  }

  @Test
  void keepsPostWithOneLine() {
    assertEquals(RAW, productOf(ONE_LINE_POST));
    assertEquals(oneLinePostBefore, jdbc.queryForMap(POST_COLUMNS, ONE_LINE_POST));
  }

  @Test
  void secondLineIsRefusedByDatabase() {
    assertThrows(DataIntegrityViolationException.class,
        () -> insertLine(ONE_LINE_POST, CLEANED, CLEANED_TOTAL_GRAMS));
  }

  private void insertOldData() {
    for (long id : new long[] {SELLER, BUYER}) {
      jdbc.update("INSERT INTO app_user (id, phone, password_hash, full_name, default_address,"
          + " role, seller, created_at, updated_at)"
          + " VALUES (?, ?, 'x', 'Name', 'Address', 'USER', ?, now(), now())",
          id, "+8490000000" + id, id == SELLER);
    }
    insertPost(TWO_LINE_POST, "Both types", false);
    insertPost(ONE_LINE_POST, "Raw only", true);
    insertLine(TWO_LINE_POST, RAW, SPLIT_RAW_GRAMS);
    insertLine(TWO_LINE_POST, CLEANED, CLEANED_TOTAL_GRAMS);
    insertLine(ONE_LINE_POST, RAW, OTHER_RAW_GRAMS);
    // The IDs above are explicit, so the sequence must pass them, as in a real database.
    jdbc.queryForObject("SELECT setval(pg_get_serial_sequence('listing', 'id'), ?)", Long.class,
        ONE_LINE_POST);
    jdbc.update("INSERT INTO customer_order (id, buyer_id, seller_id, status, total_amount,"
        + " delivery_address, phone, created_at, updated_at)"
        + " VALUES (?, ?, ?, 'PLACED', 2, 'Address', '+84900000002', now(), now())",
        ORDER, BUYER, SELLER);
    for (String code : new String[] {RAW, CLEANED}) {
      jdbc.update("INSERT INTO order_line (order_id, listing_id, listing_title, product_code,"
          + " price_per_100g, grams, sugar, dried_apple, line_total)"
          + " VALUES (?, ?, 'Both types', ?, 2, 50, true, true, 1)",
          ORDER, TWO_LINE_POST, code);
      jdbc.update("INSERT INTO cart_item (buyer_id, listing_id, product_code, grams, sugar,"
          + " dried_apple, created_at, updated_at) VALUES (?, ?, ?, 50, true, true, now(), now())",
          BUYER, TWO_LINE_POST, code);
    }
  }

  private void insertPost(long id, String title, boolean active) {
    jdbc.update("INSERT INTO listing (id, seller_id, title, description, active, created_at,"
        + " updated_at) VALUES (?, ?, ?, 'Fresh', ?, now(), now())", id, SELLER, title, active);
  }

  private void insertLine(long listingId, String code, long grams) {
    jdbc.update("INSERT INTO listing_line (listing_id, product_code, price_per_100g, grams)"
        + " VALUES (?, ?, 2000000, ?)", listingId, code, grams);
  }

  private long count(String table) {
    return jdbc.queryForObject("SELECT count(*) FROM " + table, Long.class);
  }

  private long newPost() {
    List<Long> ids = jdbc.queryForList("SELECT id FROM listing WHERE id NOT IN (?, ?)", Long.class,
        TWO_LINE_POST, ONE_LINE_POST);
    assertEquals(1, ids.size());
    return ids.get(0);
  }

  private String productOf(long listingId) {
    return jdbc.queryForObject("SELECT product_code FROM listing_line WHERE listing_id = ?",
        String.class, listingId);
  }

  private long gramsOf(String code) {
    return jdbc.queryForObject("SELECT sum(n.grams) FROM listing_line n JOIN listing l"
        + " ON l.id = n.listing_id WHERE l.seller_id = ? AND n.product_code = ?",
        Long.class, SELLER, code);
  }
}
