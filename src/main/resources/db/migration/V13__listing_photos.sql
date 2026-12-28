CREATE TABLE listing_photo (
  listing_id bigint       NOT NULL REFERENCES listing (id),
  position   integer      NOT NULL CHECK (position >= 0),
  url        varchar(500) NOT NULL,
  PRIMARY KEY (listing_id, position)
);
