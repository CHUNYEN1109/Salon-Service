-- Tenant root table. Every tenant-owned table added later references salon(id) via salon_id.
CREATE TABLE salon (
    id          UUID PRIMARY KEY,
    name        VARCHAR(200) NOT NULL,
    plan        VARCHAR(50)  NOT NULL DEFAULT 'TRIAL',
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
