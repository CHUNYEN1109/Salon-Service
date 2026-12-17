-- People who log in: salon owners, stylists and reception.
-- identity_subject is the OIDC "sub" claim from Keycloak, used to map a login to a staff row.
CREATE TABLE staff (
    id               uuid        PRIMARY KEY DEFAULT uuid_v7(),
    salon_id         uuid        NOT NULL REFERENCES salon (id) ON DELETE CASCADE,
    identity_subject text        NOT NULL,
    email            text        NOT NULL,
    display_name     text        NOT NULL,
    role             text        NOT NULL,
    active           boolean     NOT NULL DEFAULT true,
    created_at       timestamptz NOT NULL DEFAULT now(),
    updated_at       timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT staff_salon_id_id_key       UNIQUE (salon_id, id),
    CONSTRAINT staff_identity_subject_key  UNIQUE (identity_subject),
    CONSTRAINT staff_role_valid            CHECK (role IN ('OWNER', 'STYLIST', 'RECEPTION')),
    CONSTRAINT staff_email_length          CHECK (char_length(email) BETWEEN 3 AND 320),
    CONSTRAINT staff_display_name_length   CHECK (char_length(display_name) BETWEEN 1 AND 200)
);

-- One account per email within a salon, case-insensitive.
CREATE UNIQUE INDEX staff_salon_email_key ON staff (salon_id, lower(email));

CREATE TRIGGER staff_set_updated_at
    BEFORE UPDATE ON staff
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
