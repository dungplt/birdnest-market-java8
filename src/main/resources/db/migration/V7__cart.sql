CREATE TABLE cart_item (
  buyer_id     bigint      NOT NULL REFERENCES app_user (id),
  listing_id   bigint      NOT NULL,
  product_code varchar(20) NOT NULL,
  grams        bigint      NOT NULL CHECK (grams BETWEEN 50 AND 1000000 AND grams % 50 = 0),
  sugar        boolean     NOT NULL,
  dried_apple  boolean     NOT NULL,
  created_at   timestamptz NOT NULL,
  updated_at   timestamptz NOT NULL,
  PRIMARY KEY (buyer_id, listing_id, product_code),
  FOREIGN KEY (listing_id) REFERENCES listing (id),
  FOREIGN KEY (product_code) REFERENCES product (code)
);

ALTER TABLE order_line ADD COLUMN listing_id bigint;
ALTER TABLE order_line ADD COLUMN listing_title varchar(150);
UPDATE order_line l SET listing_id = o.listing_id, listing_title = o.listing_title
  FROM customer_order o WHERE o.id = l.order_id;
ALTER TABLE order_line ALTER COLUMN listing_id SET NOT NULL;
ALTER TABLE order_line ALTER COLUMN listing_title SET NOT NULL;
ALTER TABLE order_line ADD FOREIGN KEY (listing_id) REFERENCES listing (id);
ALTER TABLE order_line DROP CONSTRAINT order_line_pkey;
ALTER TABLE order_line ADD PRIMARY KEY (order_id, listing_id, product_code);
ALTER TABLE customer_order DROP COLUMN listing_id;
ALTER TABLE customer_order DROP COLUMN listing_title;
ALTER TABLE customer_order DROP CONSTRAINT customer_order_payment_method_check;
ALTER TABLE customer_order ADD CHECK (payment_method IN ('COD', 'ONLINE'));
