-- Salon customers whose hairstyle history we track.
-- Contact details are PII: they must never be sent to AI providers (CLAUDE.md "Privacy").
CREATE EXTENSION IF NOT EXISTS pg_trgm;   -- fuzzy name search ("jen" finds "Jennifer")

CREATE TABLE client (
    id                 uuid        PRIMARY KEY DEFAULT uuid_v7(),
    salon_id           uuid        NOT NULL REFERENCES salon (id) ON DELETE CASCADE,
    full_name          text        NOT NULL,
    email              text,
    phone              text,
    hair_type          text,
    hair_notes         text,
    photo_consent      boolean     NOT NULL DEFAULT false,
    photo_consent_at   timestamptz,
    archived_at        timestamptz,   -- hidden from lists; hard DELETE is used for erasure requests
    created_at         timestamptz NOT NULL DEFAULT now(),
    updated_at         timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT client_salon_id_id_key     UNIQUE (salon_id, id),
    CONSTRAINT client_full_name_length    CHECK (char_length(full_name) BETWEEN 1 AND 200),
    CONSTRAINT client_email_length        CHECK (email IS NULL OR char_length(email) BETWEEN 3 AND 320),
    CONSTRAINT client_phone_length        CHECK (phone IS NULL OR char_length(phone) BETWEEN 3 AND 40),
    CONSTRAINT client_hair_type_valid     CHECK (hair_type IS NULL OR hair_type IN ('STRAIGHT', 'WAVY', 'CURLY', 'COILY')),
    CONSTRAINT client_notes_length        CHECK (char_length(hair_notes) <= 4000),
    -- Consent timestamp is recorded exactly when consent is given.
    CONSTRAINT client_consent_timestamp   CHECK (photo_consent = (photo_consent_at IS NOT NULL))
);

-- Client list: active clients of a salon, alphabetical. Partial index skips archived rows.
-- id is the tie-breaker for keyset pagination: WHERE (lower(full_name), id) > (:lastName, :lastId).
CREATE INDEX client_active_by_name_idx ON client (salon_id, lower(full_name), id) WHERE archived_at IS NULL;

-- Client search by partial name.
CREATE INDEX client_name_trgm_idx ON client USING gin (lower(full_name) gin_trgm_ops);

CREATE TRIGGER client_set_updated_at
    BEFORE UPDATE ON client
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
