CREATE TABLE product (
  code               varchar(20) PRIMARY KEY,
  min_price_per_100g bigint      NOT NULL CHECK (min_price_per_100g > 0)
);
INSERT INTO product (code, min_price_per_100g) VALUES
  ('RAW_NEST', 1700000),
  ('CLEANED_NEST', 2600000);

CREATE TABLE seller_stock (
  seller_id    bigint      NOT NULL REFERENCES app_user (id),
  product_code varchar(20) NOT NULL REFERENCES product (code),
  grams        bigint      NOT NULL CHECK (grams BETWEEN 0 AND 1000000 AND grams % 50 = 0),
  updated_at   timestamptz NOT NULL,
  PRIMARY KEY (seller_id, product_code)
);

CREATE TABLE seller_price (
  seller_id      bigint      NOT NULL REFERENCES app_user (id),
  product_code   varchar(20) NOT NULL REFERENCES product (code),
  price_per_100g bigint      NOT NULL CHECK (price_per_100g > 0),
  updated_at     timestamptz NOT NULL,
  PRIMARY KEY (seller_id, product_code)
);

CREATE TABLE platform_setting (
  setting_key   varchar(50) PRIMARY KEY,
  setting_value int,
  updated_by    bigint REFERENCES app_user (id),
  updated_at    timestamptz
);
INSERT INTO platform_setting (setting_key, setting_value) VALUES
  ('order_confirm_timeout_days', NULL),
  ('preorder_stock_timeout_days', NULL),
  ('pre_pay_pct', NULL),
  ('deposit_seller_pct', 80),
  ('deposit_platform_pct', 20),
  ('cleaning_loss_pct', NULL);
