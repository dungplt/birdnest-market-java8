package com.birdnest.market.setting;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import org.springframework.jdbc.core.JdbcTemplate;

/** Shared test data of the settings: the seed reset, request bodies, and lookup of one setting. */
public final class SettingTestData {

  private static final String RESET_SQL = "UPDATE platform_setting SET setting_value = CASE"
      + " setting_key WHEN 'deposit_seller_pct' THEN 80 WHEN 'deposit_platform_pct' THEN 20"
      + " WHEN 'order_confirm_timeout_days' THEN 2"
      + " ELSE NULL END, updated_by = NULL, updated_at = NULL";
  private static final String ITEMS = "items";
  private static final String KEY = "key";
  private static final String VALUE = "value";

  private SettingTestData() {}

  /**
   * Puts the seed values back: deposit 80 and 20, confirm timeout 2, the other values
   * NULL, and no audit columns.
   * Each test that changes a setting calls this after it ends.
   *
   * @param jdbc the JDBC template of the test database
   */
  public static void reset(JdbcTemplate jdbc) {
    jdbc.update(RESET_SQL);
  }

  /**
   * Builds one request item.
   *
   * @param key the setting key
   * @param value the value, or null
   * @return the item
   */
  public static ObjectNode item(String key, BigDecimal value) {
    return JsonNodeFactory.instance.objectNode().put(KEY, key).put(VALUE, value);
  }

  /**
   * Builds a request body with the given items. No item gives an empty list.
   *
   * @param items the items
   * @return the JSON text of the body
   */
  public static String body(ObjectNode... items) {
    ArrayNode array = JsonNodeFactory.instance.arrayNode();
    for (ObjectNode item : items) {
      array.add(item);
    }
    return JsonNodeFactory.instance.objectNode().set(ITEMS, array).toString();
  }

  /**
   * Returns a number for a request value.
   *
   * @param value the whole number
   * @return the value as BigDecimal
   */
  public static BigDecimal num(long value) {
    return BigDecimal.valueOf(value);
  }

  /**
   * Finds one setting in a list response.
   *
   * @param body the list response
   * @param key the setting key
   * @return the setting
   */
  public static JsonNode settingOf(JsonNode body, String key) {
    for (JsonNode setting : body) {
      if (key.equals(setting.get(KEY).asText())) {
        return setting;
      }
    }
    throw new AssertionError("Setting not in the list: " + key);
  }
}
