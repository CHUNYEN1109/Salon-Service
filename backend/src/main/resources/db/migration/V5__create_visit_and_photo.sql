-- Hairstyle history: one visit per appointment, with optional before/after/reference photos.

CREATE TABLE visit (
    id               uuid        PRIMARY KEY DEFAULT uuid_v7(),
    salon_id         uuid        NOT NULL,
    client_id        uuid        NOT NULL,
    stylist_id       uuid,                    -- NULL if the stylist's account is deleted
    visited_at       timestamptz NOT NULL,
    style_name       text        NOT NULL,    -- e.g. "Textured bob"
    services         text[]      NOT NULL DEFAULT '{}',  -- e.g. {CUT, COLOUR, TREATMENT}
    colour_formula   text,
    products_used    text,
    notes            text,
    client_rating    smallint,
    created_at       timestamptz NOT NULL DEFAULT now(),
    updated_at       timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT visit_salon_id_id_key   UNIQUE (salon_id, id),
    CONSTRAINT visit_client_fk  FOREIGN KEY (salon_id, client_id)  REFERENCES client (salon_id, id) ON DELETE CASCADE,
    CONSTRAINT visit_stylist_fk FOREIGN KEY (salon_id, stylist_id) REFERENCES staff (salon_id, id)  ON DELETE SET NULL (stylist_id),
    CONSTRAINT visit_style_name_length CHECK (char_length(style_name) BETWEEN 1 AND 200),
    CONSTRAINT visit_text_lengths      CHECK (char_length(colour_formula) <= 2000
                                              AND char_length(products_used) <= 2000
                                              AND char_length(notes) <= 4000),
    CONSTRAINT visit_services_valid    CHECK (services <@ ARRAY['CUT', 'COLOUR', 'HIGHLIGHTS', 'PERM', 'STRAIGHTENING',
                                                                'TREATMENT', 'STYLING', 'EXTENSIONS']::text[]),
    CONSTRAINT visit_rating_range      CHECK (client_rating BETWEEN 1 AND 5)
);

-- A client's history timeline, newest first (the main screen of the app).
-- id DESC is the tie-breaker for keyset pagination: WHERE (visited_at, id) < (:lastAt, :lastId).
CREATE INDEX visit_client_timeline_idx ON visit (salon_id, client_id, visited_at DESC, id DESC);
-- A stylist's recent work; also covers the stylist foreign key.
CREATE INDEX visit_stylist_idx ON visit (salon_id, stylist_id, visited_at DESC) WHERE stylist_id IS NOT NULL;

CREATE TRIGGER visit_set_updated_at
    BEFORE UPDATE ON visit
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();


-- Photo metadata only; the image bytes live in S3 under storage_key.
CREATE TABLE photo (
    id            uuid        PRIMARY KEY DEFAULT uuid_v7(),
    salon_id      uuid        NOT NULL,
    client_id     uuid        NOT NULL,
    visit_id      uuid,                       -- NULL for photos not tied to a visit (e.g. AI source photo)
    kind          text        NOT NULL,
    storage_key   text        NOT NULL,
    content_type  text        NOT NULL,
    size_bytes    bigint      NOT NULL,
    taken_at      timestamptz NOT NULL DEFAULT now(),
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT photo_salon_id_id_key   UNIQUE (salon_id, id),
    CONSTRAINT photo_storage_key_key   UNIQUE (storage_key),
    CONSTRAINT photo_client_fk FOREIGN KEY (salon_id, client_id) REFERENCES client (salon_id, id) ON DELETE CASCADE,
    CONSTRAINT photo_visit_fk  FOREIGN KEY (salon_id, visit_id)  REFERENCES visit (salon_id, id)  ON DELETE SET NULL (visit_id),
    CONSTRAINT photo_kind_valid         CHECK (kind IN ('BEFORE', 'AFTER', 'REFERENCE', 'AI_SOURCE')),
    CONSTRAINT photo_content_type_valid CHECK (content_type IN ('image/jpeg', 'image/png', 'image/webp', 'image/heic')),
    CONSTRAINT photo_size_range         CHECK (size_bytes BETWEEN 1 AND 20971520)   -- max 20 MiB
);

CREATE INDEX photo_client_idx ON photo (salon_id, client_id, taken_at DESC, id DESC);
CREATE INDEX photo_visit_idx  ON photo (salon_id, visit_id) WHERE visit_id IS NOT NULL;

CREATE TRIGGER photo_set_updated_at
    BEFORE UPDATE ON photo
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
