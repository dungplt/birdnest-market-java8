-- A post has one line. A post with two lines is split: the raw line stays on the old post, and the
-- cleaned line moves to a new post, with its cart items and order lines.
CREATE TEMPORARY TABLE split_post ON COMMIT DROP AS
SELECT listing_id AS old_id,
       nextval(pg_get_serial_sequence('listing', 'id')) AS new_id
FROM listing_line
GROUP BY listing_id
HAVING count(*) > 1;

INSERT INTO listing (id, seller_id, title, description, active, created_at, updated_at)
SELECT s.new_id, l.seller_id, l.title, l.description, l.active, l.created_at, l.updated_at
FROM split_post s JOIN listing l ON l.id = s.old_id;

UPDATE listing_line t SET listing_id = s.new_id FROM split_post s
WHERE t.listing_id = s.old_id AND t.product_code = 'CLEANED_NEST';
UPDATE cart_item t SET listing_id = s.new_id FROM split_post s
WHERE t.listing_id = s.old_id AND t.product_code = 'CLEANED_NEST';
UPDATE order_line t SET listing_id = s.new_id FROM split_post s
WHERE t.listing_id = s.old_id AND t.product_code = 'CLEANED_NEST';

-- Deferred: a change of type inserts the new line before it deletes the old one.
ALTER TABLE listing_line ADD CONSTRAINT uq_listing_line_listing UNIQUE (listing_id)
  DEFERRABLE INITIALLY DEFERRED;

-- Search without accents and capital letters.
CREATE EXTENSION IF NOT EXISTS unaccent;
CREATE FUNCTION search_text(value text) RETURNS text
  LANGUAGE sql STABLE
  AS $$ SELECT lower(public.unaccent(normalize(value, NFC))) $$;
