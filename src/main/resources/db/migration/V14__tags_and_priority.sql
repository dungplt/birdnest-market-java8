-- Tags and priority on posts. The change to listing is first, so its lock is taken one time.
ALTER TABLE listing
    ADD COLUMN priority integer NOT NULL DEFAULT 0 CHECK (priority BETWEEN 0 AND 100),
    ADD COLUMN priority_ends_at timestamptz NULL;

CREATE TABLE tag (
    code    varchar(50) PRIMARY KEY,
    name_vi varchar(50) NOT NULL,
    name_en varchar(50) NOT NULL,
    special boolean     NOT NULL,
    active  boolean     NOT NULL,
    starts_at timestamptz NULL,
    ends_at   timestamptz NULL,
    CHECK (ends_at > starts_at)
);

CREATE TABLE listing_tag (
    listing_id bigint      REFERENCES listing (id),
    tag_code   varchar(50) REFERENCES tag (code),
    ends_at    timestamptz NULL,
    PRIMARY KEY (listing_id, tag_code)
);

CREATE INDEX idx_listing_tag_tag ON listing_tag (tag_code);

INSERT INTO tag (code, name_vi, name_en, special, active) VALUES
    ('GIFT', 'Quà biếu', 'Gift', FALSE, TRUE),
    ('WHOLESALE', 'Bán sỉ', 'Wholesale', FALSE, TRUE),
    ('FEATURED', 'Nổi bật', 'Featured', TRUE, TRUE),
    ('TET_GIFT', 'Quà Tết', 'Tet gift', TRUE, FALSE);

-- admin_id has no foreign key: the check of the key can deadlock with the lock of the user row.
CREATE TABLE promotion_change (
    id          bigserial   PRIMARY KEY,
    changed_at  timestamptz NOT NULL,
    admin_id    bigint      NOT NULL,
    listing_id  bigint      NULL REFERENCES listing (id),
    tag_code    varchar(50) NULL REFERENCES tag (code),
    before_text text        NULL,
    after_text  text        NOT NULL,
    CHECK (num_nonnulls(listing_id, tag_code) = 1)
);

CREATE INDEX idx_promotion_change_listing ON promotion_change (listing_id, id DESC);
CREATE INDEX idx_promotion_change_tag ON promotion_change (tag_code, id DESC);
