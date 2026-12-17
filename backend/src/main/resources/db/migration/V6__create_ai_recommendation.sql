-- AI hairstyle recommendations.
--   recommendation      one request: "suggest styles for this client from this photo"
--   recommended_style   each style Claude suggested (stored as rows so they can be listed, chosen and reported on)
--   generated_image     one preview-image job per style; doubles as the work queue for the async worker
--
-- Everything here derives from the client's face photo, so it is deleted with the photo/client
-- (ON DELETE CASCADE) to honour consent withdrawal and erasure requests.

CREATE TABLE recommendation (
    id               uuid        PRIMARY KEY DEFAULT uuid_v7(),
    salon_id         uuid        NOT NULL,
    client_id        uuid        NOT NULL,
    source_photo_id  uuid        NOT NULL,
    requested_by     uuid,                    -- staff member; NULL if their account is deleted
    preferences      jsonb       NOT NULL DEFAULT '{}',   -- e.g. {"length": "short", "maintenance": "low"}
    model            text        NOT NULL,    -- AI model id used, for audit and quality tracking
    status           text        NOT NULL DEFAULT 'PENDING',
    error_message    text,
    completed_at     timestamptz,
    created_at       timestamptz NOT NULL DEFAULT now(),
    updated_at       timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT recommendation_salon_id_id_key UNIQUE (salon_id, id),
    CONSTRAINT recommendation_client_fk    FOREIGN KEY (salon_id, client_id)       REFERENCES client (salon_id, id) ON DELETE CASCADE,
    CONSTRAINT recommendation_photo_fk     FOREIGN KEY (salon_id, source_photo_id) REFERENCES photo (salon_id, id)  ON DELETE CASCADE,
    CONSTRAINT recommendation_requester_fk FOREIGN KEY (salon_id, requested_by)    REFERENCES staff (salon_id, id)  ON DELETE SET NULL (requested_by),
    CONSTRAINT recommendation_status_valid CHECK (status IN ('PENDING', 'COMPLETED', 'FAILED')),
    CONSTRAINT recommendation_preferences_object CHECK (jsonb_typeof(preferences) = 'object'),
    CONSTRAINT recommendation_completed_consistent CHECK ((status = 'PENDING') = (completed_at IS NULL))
);

CREATE INDEX recommendation_client_idx    ON recommendation (salon_id, client_id, created_at DESC, id DESC);
CREATE INDEX recommendation_photo_idx     ON recommendation (salon_id, source_photo_id);
CREATE INDEX recommendation_requester_idx ON recommendation (salon_id, requested_by) WHERE requested_by IS NOT NULL;

CREATE TRIGGER recommendation_set_updated_at
    BEFORE UPDATE ON recommendation
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();


CREATE TABLE recommended_style (
    id                 uuid        PRIMARY KEY DEFAULT uuid_v7(),
    salon_id           uuid        NOT NULL,
    recommendation_id  uuid        NOT NULL,
    position           smallint    NOT NULL,   -- 1 = best match
    name               text        NOT NULL,
    description        text        NOT NULL,
    rationale          text        NOT NULL,   -- why it suits this client
    maintenance_level  text        NOT NULL,
    image_prompt       text        NOT NULL,   -- prompt sent to the image-generation provider
    chosen_at          timestamptz,            -- set when the stylist picks this style
    created_at         timestamptz NOT NULL DEFAULT now(),
    updated_at         timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT recommended_style_salon_id_id_key UNIQUE (salon_id, id),
    CONSTRAINT recommended_style_position_key    UNIQUE (recommendation_id, position),
    CONSTRAINT recommended_style_recommendation_fk FOREIGN KEY (salon_id, recommendation_id)
        REFERENCES recommendation (salon_id, id) ON DELETE CASCADE,
    CONSTRAINT recommended_style_position_range    CHECK (position BETWEEN 1 AND 10),
    CONSTRAINT recommended_style_maintenance_valid CHECK (maintenance_level IN ('LOW', 'MEDIUM', 'HIGH')),
    CONSTRAINT recommended_style_name_length       CHECK (char_length(name) BETWEEN 1 AND 200)
);

-- recommended_style_position_key (recommendation_id, position) covers lookups by recommendation;
-- this one covers the composite tenant FK.
CREATE INDEX recommended_style_recommendation_idx ON recommended_style (salon_id, recommendation_id);

CREATE TRIGGER recommended_style_set_updated_at
    BEFORE UPDATE ON recommended_style
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();


CREATE TABLE generated_image (
    id                    uuid        PRIMARY KEY DEFAULT uuid_v7(),
    salon_id              uuid        NOT NULL,
    recommended_style_id  uuid        NOT NULL,
    provider              text        NOT NULL,   -- which ImageGenerationProvider produced it
    status                text        NOT NULL DEFAULT 'QUEUED',
    attempts              smallint    NOT NULL DEFAULT 0,
    storage_key           text,                   -- S3 key once SUCCEEDED
    error_message         text,
    run_after             timestamptz NOT NULL DEFAULT now(),   -- retry back-off
    completed_at          timestamptz,
    created_at            timestamptz NOT NULL DEFAULT now(),
    updated_at            timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT generated_image_salon_id_id_key UNIQUE (salon_id, id),
    CONSTRAINT generated_image_storage_key_key UNIQUE (storage_key),
    CONSTRAINT generated_image_style_fk FOREIGN KEY (salon_id, recommended_style_id)
        REFERENCES recommended_style (salon_id, id) ON DELETE CASCADE,
    CONSTRAINT generated_image_status_valid   CHECK (status IN ('QUEUED', 'RUNNING', 'SUCCEEDED', 'FAILED')),
    CONSTRAINT generated_image_attempts_range CHECK (attempts BETWEEN 0 AND 10),
    CONSTRAINT generated_image_result_consistent CHECK (
        (status = 'SUCCEEDED') = (storage_key IS NOT NULL)
        AND (status IN ('SUCCEEDED', 'FAILED')) = (completed_at IS NOT NULL))
);

CREATE INDEX generated_image_style_idx ON generated_image (salon_id, recommended_style_id);

-- Worker queue: tiny partial index over only the jobs still waiting, ordered by when they may run.
-- Claimed with: UPDATE ... WHERE id = (SELECT id ... WHERE status = 'QUEUED' AND run_after <= now()
--               ORDER BY run_after LIMIT 1 FOR UPDATE SKIP LOCKED)
CREATE INDEX generated_image_queue_idx ON generated_image (run_after) WHERE status = 'QUEUED';

CREATE TRIGGER generated_image_set_updated_at
    BEFORE UPDATE ON generated_image
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
